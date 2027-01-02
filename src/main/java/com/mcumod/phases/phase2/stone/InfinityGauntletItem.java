package com.mcumod.phases.phase2.stone;

import com.mcumod.phases.phase2.synth.Infinite;
import com.mcumod.phases.phase2.synth.VisionStone;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase3.ability.NanoGauntlet;
import com.mcumod.phases.phase3.ability.StonePouch;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

/**
 * Forged in the light of a star to hold the six stones. Crouch and use it to set one that is carried; in the inventory, right
 * click it with a stone to set it, with nothing to take out the one in use.
 */
public class InfinityGauntletItem extends Item {

	public InfinityGauntletItem(Properties properties) {
		super(properties);
	}

	public static GauntletStones stones(ItemStack stack) {
		return stack.getOrDefault(Phase2Items.GAUNTLET_STONES, GauntletStones.EMPTY);
	}

	public static ItemStack put(ItemStack stack, GauntletStones stones) {
		stack.set(Phase2Items.GAUNTLET_STONES, stones);
		if (!stack.is(Phase2Items.INFINITY_GAUNTLET)) return stack;
		// What the model shows, one flag per stone.
		List<Boolean> shown = new ArrayList<>();
		for (int i = 0; i < GauntletStones.STONES; i++) shown.add(stones.has(i));
		stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), shown, List.of(), List.of()));
		return stack;
	}

	public static ItemStack complete() {
		return put(new ItemStack(Phase2Items.INFINITY_GAUNTLET), new GauntletStones(GauntletStones.ALL, 0));
	}

	/** What holds the stones somebody uses: the gauntlet in either hand, else Ultron himself, or the Mark 85 with its own on, or nothing. Both sides. */
	public static ItemStack worn(Player player) {
		if (player.getMainHandItem().is(Phase2Items.INFINITY_GAUNTLET)) return player.getMainHandItem();
		if (player.getOffhandItem().is(Phase2Items.INFINITY_GAUNTLET)) return player.getOffhandItem();
		return Infinite.is(player) || VisionStone.isInUse(player) ? Infinite.worn(player) : NanoGauntlet.worn(player);
	}

	public static boolean wears(Player player, InfinityStone stone) {
		ItemStack worn = worn(player);
		return !worn.isEmpty() && stones(worn).has(stone.ordinal());
	}

	/** The one whose powers answer the keys, or null. */
	public static InfinityStone selected(Player player) {
		ItemStack worn = worn(player);
		GauntletStones stones = worn.isEmpty() ? GauntletStones.EMPTY : stones(worn);
		return stones.isEmpty() ? null : InfinityStone.values()[stones.selected()];
	}

	private static InfinityStone stoneOf(ItemStack stack) {
		for (InfinityStone stone : InfinityStone.values()) if (stack.is(stone.bare())) return stone;
		return null;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!player.isShiftKeyDown()) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer bearer)) return InteractionResult.SUCCESS;
		ItemStack gauntlet = player.getItemInHand(hand);
		GauntletStones stones = stones(gauntlet);
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			ItemStack carried = player.getInventory().getItem(i);
			InfinityStone stone = stoneOf(carried);
			if (stone == null || stones.has(stone.ordinal())) continue;
			bearer.sendOverlayMessage(Component.translatable("message.mcu.gauntlet_set", carried.getHoverName(), Integer.bitCount(stones.set()) + 1));
			put(gauntlet, stones.with(stone.ordinal(), StoneOrigin.of(carried)));
			carried.shrink(1);
			level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5f, 0.7f);
			level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
			return InteractionResult.SUCCESS_SERVER;
		}
		bearer.sendOverlayMessage(Component.translatable("message.mcu.gauntlet_none"));
		return InteractionResult.FAIL;
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack gauntlet, ItemStack carried, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
		return StonePouch.click(gauntlet, carried, slot, action, player, cursor);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		StonePouch.describe(stack, lines);
	}

	@Override
	public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
		return StonePouch.image(stack);
	}
}
