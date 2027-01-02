package com.mcumod.phases.phase3.ability;

import com.mcumod.McuMod;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.SuitParts;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.SuitCarrierItem;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase2.stone.InfinityStone;
import com.mcumod.phases.phase2.stone.StoneOrigin;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.ward.Lent;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * What holds Infinity Stones, handled in the inventory as a bundle is: the gauntlet, the breastplate of the Mark 85, and the housing that one is
 * folded in. The wheel of the mouse chooses one, a right click takes it out, a click with one in hand puts it in. Nobody has to wear the suit, nor
 * to be able to: stones were left in some.
 */
public final class StonePouch {

	/** C2S: the one they chose, in what lies in that slot of the open menu. */
	public record Choose(int slot, int stone) implements CustomPacketPayload {
		public static final Type<Choose> TYPE = new Type<>(McuMod.id("choose_stone"));
		static final StreamCodec<ByteBuf, Choose> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choose::slot, ByteBufCodecs.VAR_INT, Choose::stone, Choose::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The six sockets under the name, the chosen one marked. */
	public record Sockets(GauntletStones stones) implements TooltipComponent {
	}

	private StonePouch() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(Choose.TYPE, Choose.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Choose.TYPE, (wish, context) -> {
			ServerPlayer player = context.player();
			if (!player.isAlive() || player.isSpectator() || wish.slot() < 0 || wish.slot() >= player.containerMenu.slots.size()) return;
			choose(player.containerMenu.slots.get(wish.slot()), wish.stone(), player);
		});
	}

	/** The piece that has the sockets: the thing itself, or the breastplate folded in it. Null when there is none. */
	private static ItemStack holder(ItemStack mine, List<ItemStack> folded) {
		if (mine.is(Phase2Items.INFINITY_GAUNTLET)) return mine;
		if (!(mine.getItem() instanceof SuitCarrierItem)) return SuitParts.holds(mine, Phase3Suits.MARK_85, SuitPart.TORSO) ? mine : null;
		return folded.stream().filter(piece -> SuitParts.holds(piece, Phase3Suits.MARK_85, SuitPart.TORSO)).findFirst().orElse(null);
	}

	private static List<ItemStack> folded(ItemStack mine) {
		return mine.getItem() instanceof SuitCarrierItem ? SuitCarrierItem.contents(mine) : List.of();
	}

	/** Those in there, or null for what has no sockets. */
	public static GauntletStones stones(ItemStack mine) {
		ItemStack holder = mine.isEmpty() ? null : holder(mine, folded(mine));
		return holder == null ? null : InfinityGauntletItem.stones(holder);
	}

	public static Optional<TooltipComponent> image(ItemStack mine) {
		return Optional.ofNullable(stones(mine)).map(Sockets::new);
	}

	/** The three gestures. */
	public static void describe(ItemStack mine, Consumer<Component> lines) {
		if (stones(mine) == null) return;
		for (String one : List.of("scroll", "out", "in")) lines.accept(Component.translatable("tooltip.mcu.stones_" + one).withStyle(ChatFormatting.GRAY));
	}

	private static void put(Slot slot, ItemStack mine, GauntletStones stones) {
		List<ItemStack> folded = folded(mine);
		InfinityGauntletItem.put(holder(mine, folded), stones);
		if (!folded.isEmpty()) mine.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(folded));
		slot.set(mine); // the hero equipment only hands out copies
	}

	/** Whether they may change what is in it: the suit they wear cannot be taken off by hand, but its stones can. A lent one is not theirs. */
	private static boolean mayChange(Slot slot, ItemStack mine, Player player) {
		if (Lent.is(holder(mine, folded(mine)))) return false;
		boolean worn = slot.container instanceof Inventory inventory && inventory.player == player && slot.getContainerSlot() == Inventory.INVENTORY_SIZE + EquipmentSlot.CHEST.getIndex();
		return worn || slot.allowModification(player);
	}

	/** Both sides, as the click that follows. */
	public static void choose(Slot slot, int stone, Player player) {
		ItemStack mine = slot.getItem();
		GauntletStones stones = stones(mine);
		if (stones == null || stones.select(stone) == stones || !mayChange(slot, mine, player)) return;
		put(slot, mine, stones.select(stone));
	}

	/** The following one that is there, or the one before. */
	public static int beside(GauntletStones stones, int way) {
		for (int i = 1; i < GauntletStones.STONES; i++) {
			int stone = Math.floorMod(stones.selected() + i * way, GauntletStones.STONES);
			if (stones.has(stone)) return stone;
		}
		return stones.selected();
	}

	/** @return whether the click is used up */
	public static boolean click(ItemStack mine, ItemStack held, Slot slot, ClickAction click, Player player, SlotAccess hand) {
		GauntletStones stones = stones(mine);
		if (stones == null) return false;
		if (held.isEmpty()) {
			if (click != ClickAction.SECONDARY || stones.isEmpty() || !mayChange(slot, mine, player)) return false;
			int out = stones.selected();
			put(slot, mine, stones.without(out));
			hand.set(InfinityStone.values()[out].bare(stones.universe(out)));
			player.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.8f, 0.7f);
			return true;
		}
		for (InfinityStone stone : InfinityStone.values()) {
			if (!held.is(stone.bare()) || stones.has(stone.ordinal()) || !mayChange(slot, mine, player)) continue;
			int universe = StoneOrigin.of(held);
			held.shrink(1);
			put(slot, mine, stones.with(stone.ordinal(), universe));
			player.playSound(SoundEvents.AMETHYST_BLOCK_PLACE, 0.8f, 1.2f);
			return true;
		}
		return false;
	}
}
