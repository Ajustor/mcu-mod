package com.mcumod.phases.phase1.item;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitEquipMode;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.hela.HelaItems;
import com.mcumod.phases.phase2.stone.GauntletStones;
import com.mcumod.phases.phase2.stone.InfinityGauntletItem;
import com.mcumod.phases.phase3.ability.StonePouch;
import com.mcumod.phases.phase3.space.Oxygen;
import com.mcumod.phases.stark.SuitReactor;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import com.mcumod.phases.stark.SuitCharge;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * A piece of an Iron Man suit. It carries no gameplay effect itself: abilities are granted by providers reading
 * its {@link SuitDefinition}. {@link #equipMode()} drives how it may be put on.
 */
public class MarkSuitPieceItem extends Item {

	private final SuitDefinition suit;
	private final SuitPiece piece;

	public MarkSuitPieceItem(Properties properties, SuitDefinition suit, SuitPiece piece) {
		super(properties);
		this.suit = suit;
		this.piece = piece;
	}

	public SuitDefinition suit() {
		return suit;
	}

	public SuitPiece piece() {
		return piece;
	}

	public SuitEquipMode equipMode() {
		return suit.equipMode();
	}

	/** A space suit or a mask in the inventory: a right click with a bottle plugs it in, one with nothing takes one out. The same for the reactor of a chestplate, and first for its stones. */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack mine, ItemStack held, Slot slot, ClickAction click, Player player, SlotAccess hand) {
		if (StonePouch.click(mine, held, slot, click, player, hand)) return true;
		if (SuitReactor.click(mine, held, slot, click, player, hand)) return true;
		if (click != ClickAction.SECONDARY || Oxygen.room(mine) == 0 || !slot.allowModification(player)) return false;
		if (!Oxygen.click(mine, held, hand)) return false;
		slot.set(mine); // the hero equipment only hands out copies
		return true;
	}

	/** On the ground, in fire or in lava: its reactor outlasts it. */
	@Override
	public void onDestroyed(ItemEntity entity) {
		ItemStack reactor = SuitReactor.takeOut(entity.getItem());
		if (!reactor.isEmpty()) ItemUtils.onContainerDestroyed(entity, Stream.of(reactor));
	}

	@Override
	public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
		return StonePouch.image(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		int woven = VibraniumWeave.of(stack);
		if (woven > 0) lines.accept(Component.translatable("tooltip.mcu.vibranium_weave", woven, VibraniumWeave.MOST).withStyle(ChatFormatting.LIGHT_PURPLE));
		if (SuitCharge.isIn(stack)) lines.accept(Component.translatable("tooltip.mcu.suit_charge", SuitCharge.percent(stack)).withStyle(ChatFormatting.AQUA));
		SuitReactor.describe(stack, lines);
		GauntletStones stones = InfinityGauntletItem.stones(stack);
		if (!stones.isEmpty()) lines.accept(Component.translatable("tooltip.mcu.suit_stones", Integer.bitCount(stones.set()), GauntletStones.STONES).withStyle(ChatFormatting.GOLD));
		StonePouch.describe(stack, lines);
		if (stack.is(HelaItems.headdress())) lines.accept(Component.translatable("tooltip.mcu.hela_helmet").withStyle(ChatFormatting.GRAY));
		if (Oxygen.room(stack) == 0) return;
		lines.accept(Component.translatable("tooltip.mcu.oxygen_tanks", Oxygen.tanks(stack).size(), Oxygen.room(stack), Oxygen.percent(stack)).withStyle(ChatFormatting.AQUA));
		lines.accept(Component.translatable("tooltip.mcu.oxygen_suit").withStyle(ChatFormatting.GRAY));
	}

	/** True if {@code stack} is a piece that only a gantry may put on / take off. */
	public static boolean isStationOnly(ItemStack stack) {
		return stack.getItem() instanceof MarkSuitPieceItem m && m.suit().isStationOnly();
	}
}
