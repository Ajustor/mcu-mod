package com.mcumod.phases.phase2.ability;

import com.mcumod.phases.phase2.world.MirrorDimension;
import com.mcumod.core.abilities.AbilityContext;
import com.mcumod.core.abilities.AbilityCost;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.PlayerAbility;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.block.ArmorGantryBlockEntity;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase2.entity.FlyingSuitPiece;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase1.item.Phase1Suits;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * One key for the suits that need no gantry: takes off the one being worn (Mark 42 flies apart, Mark 43 stays as a
 * sentry, Mark V, VII and the Hulkbuster go back to their carrier), otherwise calls one: the carrier in hand, Mark 42 pieces from the
 * inventory, armour stands or its own walk, the Mark 43 sentry, any other carrier ({@link SuitCarrierItem}).
 */
public final class SuitCall extends PlayerAbility {

	public static final AbilityId ID = AbilityId.mcu("suit_call");
	private static final double RANGE = 48;

	public SuitCall() {
		super(ID, IronManAbilities.PATH, new AbilityCost(ResourceType.ARC_ENERGY, 60f, 0f, 60));
	}

	@Override
	protected boolean canUse(Player player) {
		return HeroPowers.has(player, IronManAbilities.PATH);
	}

	private static boolean isPiece(ItemStack stack, SuitDefinition suit, SuitPiece piece) {
		return stack.getItem() instanceof MarkSuitPieceItem item && item.suit() == suit && item.piece() == piece;
	}

	private static boolean wears(Player player, SuitDefinition suit) {
		for (SuitPiece piece : SuitPiece.values()) {
			if (isPiece(player.getItemBySlot(ArmorGantryBlockEntity.slotOf(piece)), suit, piece)) return true;
		}
		return false;
	}

	@Override
	protected boolean run(ServerPlayer player, ServerLevel level, AbilityContext ctx) {
		for (SuitDefinition suit : new SuitDefinition[]{Phase1Suits.MARK_V, Phase1Suits.MARK_VII, Phase2Suits.HULKBUSTER}) {
			if (!wears(player, suit)) continue;
			ItemStack carrier = SuitCarrierItem.find(player, s -> ((SuitCarrierItem) s.getItem()).suit() == suit && !SuitCarrierItem.isLoaded(s));
			if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
			player.sendOverlayMessage(Component.translatable("message.mcu.no_carrier"));
			return false;
		}
		if (wears(player, Phase2Suits.MARK_42)) return disassemble(player, level);
		if (wears(player, Phase2Suits.MARK_43)) {
			ItemStack beacon = player.getMainHandItem();
			if (beacon.is(Phase2Items.VERONICA_BEACON) && SuitCarrierItem.isLoaded(beacon)) return SuitCarrierItem.toggle(player, beacon);
			if (MirrorDimension.isMirror(level)) return false; // the suit would be left behind
			SuitSentry.stepOut(level, player);
			return true;
		}
		ItemStack carrier = SuitCarrierItem.find(player, s -> SuitCarrierItem.isLoaded(s) && !s.is(Phase2Items.VERONICA_BEACON));
		if (carrier == player.getMainHandItem() && !carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		if (assemble(player, level)) return true;
		for (SuitSentry sentry : level.getEntitiesOfClass(SuitSentry.class, player.getBoundingBox().inflate(RANGE), s -> s.belongsTo(player))) {
			if (sentry.isRemote()) sentry.flyBack(level, player);
			else sentry.summon();
			return true;
		}
		if (!carrier.isEmpty()) return SuitCarrierItem.toggle(player, carrier);
		player.sendOverlayMessage(Component.translatable("message.mcu.no_suit"));
		return false;
	}

	private static boolean disassemble(ServerPlayer player, ServerLevel level) {
		for (SuitPiece piece : SuitPiece.values()) {
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			ItemStack worn = player.getItemBySlot(slot);
			if (!isPiece(worn, Phase2Suits.MARK_42, piece)) continue;
			Vec3 away = scatter(level).scale(0.5);
			FlyingSuitPiece.launch(level, player, worn, player.position().add(0, 0.4 + piece.ordinal() * 0.4, 0), away, 14, false);
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		return true;
	}

	private static boolean assemble(ServerPlayer player, ServerLevel level) {
		boolean any = false;
		for (SuitPiece piece : SuitPiece.values()) {
			int delay = piece.ordinal() * 7;
			ItemStack stored = player.getInventory().getNonEquipmentItems().stream()
					.filter(s -> isPiece(s, Phase2Suits.MARK_42, piece)).findFirst().orElse(ItemStack.EMPTY);
			if (!stored.isEmpty()) {
				Vec3 from = player.position().add(scatter(level).scale(5)).add(0, 1.5, 0);
				FlyingSuitPiece.launch(level, player, stored.split(1), from, Vec3.ZERO, delay, true);
				any = true;
				continue;
			}
			EquipmentSlot slot = ArmorGantryBlockEntity.slotOf(piece);
			for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(RANGE),
					s -> isPiece(s.getItemBySlot(slot), Phase2Suits.MARK_42, piece))) {
				FlyingSuitPiece.launch(level, player, stand.getItemBySlot(slot), stand.position().add(0, 0.4 + piece.ordinal() * 0.4, 0),
						new Vec3(0, 0.3, 0), delay + 5, true);
				stand.setItemSlot(slot, ItemStack.EMPTY);
				any = true;
				break;
			}
		}
		return any;
	}

	private static Vec3 scatter(ServerLevel level) {
		double angle = level.getRandom().nextDouble() * Math.PI * 2;
		return new Vec3(Math.cos(angle), 0.5, Math.sin(angle));
	}
}
