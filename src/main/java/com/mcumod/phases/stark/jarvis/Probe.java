package com.mcumod.phases.stark.jarvis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Knows how to read one kind of machine. See {@link Probes#register}. */
@FunctionalInterface
public interface Probe {

	/**
	 * Only asked about land that is loaded, and it loads none.
	 *
	 * @param entity null without any
	 * @param side   of that block the sensor is on; null for one that is read without a sensor
	 * @return null when that block is none of its business
	 */
	Reading read(ServerLevel level, BlockPos pos, BlockState state, BlockEntity entity, Direction side);
}
