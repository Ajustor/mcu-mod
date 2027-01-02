package com.mcumod.phases.stark;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase2.world.Reflections;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** What every machine running on an arc reactor has: the reactor one plugs into the block, and the palladium it burns. */
public final class ReactorBay {

	/** 0 for none, then the reactors in their order. */
	public static final IntegerProperty REACTOR = IntegerProperty.create("reactor", 0, ArcReactor.values().length);
	/** Ingots waiting. */
	public static final int STOCK = 16;

	private final PalladiumBurn burn = new PalladiumBurn();
	private ItemStack palladium = ItemStack.EMPTY;

	/** Null when it is empty. */
	public static ArcReactor reactor(BlockState state) {
		int which = state.getValueOrElse(REACTOR, 0);
		return which == 0 ? null : ArcReactor.values()[which - 1];
	}

	/** Takes one of those out of the hand and gives back the one that was there; 0 is none. The block is up to the machine. */
	public static void exchange(ServerPlayer player, InteractionHand hand, int before, int which) {
		if (which > 0) player.getItemInHand(hand).consume(1, player);
		if (before > 0 && !player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(new ItemStack(Phase1Items.reactors().get(before - 1)), Prediction.SERVER_ONLY);
	}

	public static void exchangeSound(Level level, BlockPos pos, int which) {
		level.playSound(null, pos, which > 0 ? SoundEvents.VAULT_INSERT_ITEM : SoundEvents.VAULT_EJECT_ITEM, SoundSource.BLOCKS, 0.8f, 1.2f);
	}

	public static void startSound(Level level, BlockPos pos, boolean on) {
		level.playSound(null, pos, on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.35f, 1.7f);
	}

	/** The machine is broken. Its palladium falls out by itself, as from any container. */
	public static void drop(Level level, BlockPos pos, BlockState state) {
		int which = state.getValue(REACTOR);
		if (which > 0 && !Reflections.holdsNothing(level, pos)) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Phase1Items.reactors().get(which - 1)));
	}

	/** One ingot, or all that fit for a crouching player; false when it is full. */
	public boolean feed(Level level, BlockPos pos, ServerPlayer player, ItemStack stack) {
		int room = STOCK - palladium.getCount();
		if (room <= 0) return false;
		int put = Math.min(player.isShiftKeyDown() ? stack.getCount() : 1, room);
		palladium = new ItemStack(Phase1Items.PALLADIUM_INGOT, palladium.getCount() + put);
		stack.consume(put, player);
		level.playSound(null, pos, SoundEvents.VAULT_INSERT_ITEM, SoundSource.BLOCKS, 0.6f, 1.6f);
		return true;
	}

	/** Uses palladium for a tick; false if there is none left. */
	public boolean burn(int lasts) {
		return burn.tick(lasts, () -> {
			if (palladium.isEmpty()) return false;
			palladium.shrink(1);
			return true;
		});
	}

	/** Whether it could work for another tick. */
	public boolean isFed(int lasts) {
		return lasts <= 0 || burn.left() > 0 || !palladium.isEmpty();
	}

	/** What it has left, if it works all the time. */
	public int minutes(int lasts) {
		return (burn.left() + palladium.getCount() * lasts) / 1200;
	}

	public ItemStack palladium() {
		return palladium;
	}

	public void setPalladium(ItemStack stack) {
		palladium = stack;
	}

	public static Component emptyWords() {
		return Component.translatable("message.mcu.arc_motor.empty").withStyle(ChatFormatting.GRAY);
	}

	/** Adds the palladium left, for those that burn some, and the signal that holds it. */
	public void tell(MutableComponent words, int lasts, boolean held) {
		if (lasts > 0) {
			words.append(" · ").append(isFed(lasts) ? Component.translatable("message.mcu.arc_motor.fuel", minutes(lasts), palladium.getCount())
					: Component.translatable("message.mcu.arc_motor.hungry").withStyle(ChatFormatting.RED));
		}
		if (held) words.append(" · ").append(Component.translatable("message.mcu.arc_motor.held").withStyle(ChatFormatting.RED));
	}

	public void write(ValueOutput out) {
		if (!palladium.isEmpty()) out.store("Fuel", ItemStack.CODEC, palladium);
		out.putInt("Burning", burn.left());
	}

	public void read(ValueInput in) {
		palladium = in.read("Fuel", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		burn.set(in.getIntOr("Burning", 0));
	}
}
