package com.mcumod.phases.stark.jarvis;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Something a relay acts on besides the redstone around it. Each relay has one of each kind, idle until it is set. See {@link RelayOutputs}. */
public interface RelayOutput {

	/** What the relay gives from now on, 0 to 15. Also said when the relay has just been put there or loaded, and again when its land has slept. */
	void emit(ServerLevel level, BlockPos relay, int strength);

	/** The relay is taken away, or its land is not loaded any more. */
	void gone(ServerLevel level, BlockPos relay);

	/** Somebody who may set this relay clicks it with that in the hand. @return whether that was for this one */
	default boolean click(ServerPlayer player, BlockPos relay, ItemStack held) {
		return false;
	}

	/** What {@link #save} wrote: kept by the relay as it is while nobody knows what it means. */
	default void load(ValueInput in) {
	}

	default void save(ValueOutput out) {
	}
}
