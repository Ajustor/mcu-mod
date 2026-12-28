package com.mcumod.phases.stark;

import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The game leaves a block alone when one crouches with something in the hand: not these machines. */
public final class CrouchClick {

	private CrouchClick() {
	}

	/** @param fits what the machine takes; anything else is still placed against it, and an empty hand takes back */
	public static void register(Block machine, Predicate<ItemStack> fits) {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || player.isSpectator()) return InteractionResult.PASS;
			BlockState state = level.getBlockState(hit.getBlockPos());
			if (!state.is(machine)) return InteractionResult.PASS;
			ItemStack held = player.getItemInHand(hand);
			return held.isEmpty() ? state.useWithoutItem(level, player, hit) : fits.test(held) ? state.useItemOn(held, level, player, hand, hit) : InteractionResult.PASS;
		});
	}
}
