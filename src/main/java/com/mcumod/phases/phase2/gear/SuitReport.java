package com.mcumod.phases.phase2.gear;

import com.mcumod.core.assist.Assistants;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Where a player's other suits are and how they fare, for whoever has something before their eyes to read it on. Only
 * what is within reach of a call, or carried: nothing is loaded for it.
 */
public record SuitReport(List<Entry> suits) {

	public static final SuitReport NONE = new SuitReport(List.of());
	private static final int PERIOD = 40, RANGE = 48, MOST = 6;

	public enum Place {
		CARRIED, STANDING, GANTRY, STAND
	}

	/** @param state 0 to 100, of the piece that is worst off */
	public record Entry(String suit, Place place, BlockPos at, int pieces, int state) {

		static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Entry::suit,
				ByteBufCodecs.VAR_INT.map(i -> Place.values()[Math.clamp(i, 0, Place.values().length - 1)], Place::ordinal), Entry::place,
				BlockPos.STREAM_CODEC, Entry::at, ByteBufCodecs.VAR_INT, Entry::pieces, ByteBufCodecs.VAR_INT, Entry::state, Entry::new);
	}

	public static final StreamCodec<ByteBuf, SuitReport> STREAM_CODEC = Entry.STREAM_CODEC.apply(ByteBufCodecs.list(MOST)).map(SuitReport::new, SuitReport::suits);

	public static void update(ServerPlayer player) {
		if (player.tickCount % PERIOD >= 10) return;
		SuitReport now = Assistants.available(player) ? look(player) : NONE;
		if (!now.equals(player.getAttachedOrElse(McuAttachments.SUIT_REPORT, NONE))) player.setAttached(McuAttachments.SUIT_REPORT, now);
	}

	private static SuitReport look(ServerPlayer player) {
		List<Entry> found = new ArrayList<>();
		BlockPos here = player.blockPosition();
		List<ItemStack> carried = new ArrayList<>(player.getInventory().getNonEquipmentItems());
		for (GearSlot slot : GearSlot.values()) if (slot != GearSlot.REACTOR) carried.add(Gear.get(player, slot));
		for (ItemStack stack : carried) if (stack.getItem() instanceof SuitCarrierItem) add(found, SuitCarrierItem.contents(stack), Place.CARRIED, BlockPos.ZERO);
		add(found, carried.stream().filter(s -> s.getItem() instanceof MarkSuitPieceItem).toList(), Place.CARRIED, BlockPos.ZERO);

		ServerLevel level = player.level();
		for (SuitSentry sentry : level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(RANGE), s -> s.belongsTo(player))) {
			add(found, worn(sentry), Place.STANDING, sentry.blockPosition());
		}
		for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(RANGE))) add(found, worn(stand), Place.STAND, stand.blockPosition());
		for (int x = here.getX() - RANGE >> 4; x <= here.getX() + RANGE >> 4; x++) {
			for (int z = here.getZ() - RANGE >> 4; z <= here.getZ() + RANGE >> 4; z++) {
				LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) continue;
				for (BlockEntity block : chunk.getBlockEntities().values()) {
					if (!(block instanceof ArmorGantryBlockEntity gantry) || gantry.rackIsEmpty()) continue;
					List<ItemStack> rack = new ArrayList<>();
					for (SuitPiece piece : SuitPiece.values()) rack.add(gantry.rackPiece(piece));
					add(found, rack, Place.GANTRY, gantry.getBlockPos());
				}
			}
		}
		found.sort(Comparator.comparing(Entry::place).thenComparingDouble(e -> e.place() == Place.CARRIED ? 0 : e.at().distSqr(here)));
		return new SuitReport(List.copyOf(found.subList(0, Math.min(MOST, found.size()))));
	}

	private static List<ItemStack> worn(net.minecraft.world.entity.LivingEntity who) {
		return List.of(who.getItemBySlot(EquipmentSlot.HEAD), who.getItemBySlot(EquipmentSlot.CHEST), who.getItemBySlot(EquipmentSlot.LEGS), who.getItemBySlot(EquipmentSlot.FEET));
	}

	/** One line a suit, however many pieces of it lie there. */
	private static void add(List<Entry> found, Collection<ItemStack> stacks, Place place, BlockPos at) {
		Map<SuitDefinition, List<ItemStack>> suits = new LinkedHashMap<>();
		for (ItemStack stack : stacks) {
			if (stack.getItem() instanceof MarkSuitPieceItem piece && piece.suit().isPowered()) suits.computeIfAbsent(piece.suit(), s -> new ArrayList<>()).add(stack);
		}
		suits.forEach((suit, pieces) -> found.add(new Entry(suit.id(), place, at, pieces.size(), pieces.stream().mapToInt(SuitReport::state).min().orElse(100))));
	}

	/** What is left of that piece, 0 to 100. */
	public static int state(ItemStack stack) {
		return stack.isDamageableItem() ? Math.round(100f * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage()) : 100;
	}
}
