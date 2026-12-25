package com.mcumod.phases.phase2.stone;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * An object made to hold one Infinity Stone (Eye of Agamotto, Loki's scepter). Crouch and use it to take the stone out, or
 * to put it back: with and without are two items, so that those already in a world stay as they were, full.
 */
public class StoneVesselItem extends Item {

	private final Supplier<Item> other;
	private final Supplier<Item> stone;
	private final boolean full;

	/** @param other the same object the other way round: empty if this one is full */
	public StoneVesselItem(Properties properties, Supplier<Item> other, Supplier<Item> stone, boolean full) {
		super(properties);
		this.other = other;
		this.stone = stone;
		this.full = full;
	}

	/** The same object once its stone is gone, or back. */
	public ItemStack turned(ItemStack stack) {
		return stack.transmuteCopy(other.get());
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!player.isShiftKeyDown()) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer)) return InteractionResult.SUCCESS;
		if (!full) {
			ItemStack found = find(player);
			if (found.isEmpty()) {
				((ServerPlayer) player).sendOverlayMessage(Component.translatable("message.mcu.no_stone", stone.get().getName(new ItemStack(stone.get()))));
				return InteractionResult.FAIL;
			}
			found.shrink(1);
		}
		ItemStack turned = turned(player.getItemInHand(hand));
		if (full) player.getInventory().placeItemBackInInventory(new ItemStack(stone.get()), Prediction.SERVER_ONLY);
		level.playSound(null, player.blockPosition(), full ? SoundEvents.AMETHYST_BLOCK_BREAK : SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.PLAYERS, 1f, full ? 0.7f : 1.2f);
		return InteractionResult.SUCCESS_SERVER.heldItemTransformedTo(turned);
	}

	private ItemStack find(Player player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).is(stone.get())) return player.getInventory().getItem(i);
		}
		return ItemStack.EMPTY;
	}
}
