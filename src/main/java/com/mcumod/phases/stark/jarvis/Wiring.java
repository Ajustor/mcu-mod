package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.platform.SuitRingBlock;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.jarvis.Fixing.Joint;
import com.mcumod.phases.stark.line.ProductionLineBlock;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.CableNetworks.Reach;
import com.mcumod.phases.stark.station.PodStationBlock;
import com.mcumod.phases.stark.station.SuitStationBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import team.reborn.energy.api.EnergyStorage;

/** {@link Fixing} in a real world, where nothing is loaded for it. */
final class Wiring {

	private record Land(ServerLevel level) implements Fixing.Place {

		@Override
		public boolean isThere(BlockPos pos) {
			return CableNetworks.isThere(level, pos);
		}

		@Override
		public boolean isCable(BlockPos pos) {
			return level.getBlockState(pos).is(StarkBlocks.CABLE);
		}

		@Override
		public boolean isServer(BlockPos pos) {
			return level.getBlockState(pos).is(StarkBlocks.JARVIS_SERVER);
		}

		@Override
		public BlockPos foot(BlockPos pos) {
			return Wiring.foot(level, pos);
		}

		/** Besides full blocks, whatever a sensor may have to read, or none could be put on a chest. */
		@Override
		public boolean takes(BlockPos pos, Direction side) {
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || state.getBlock() instanceof JarvisDeviceBlock) return false;
			if (hasSocket(level, pos, state, side)) return true;
			for (Direction other : Direction.values()) if (hasSocket(level, pos, state, other)) return false; // a machine, but not there
			return state.isCollisionShapeFullBlock(level, pos) || state.hasBlockEntity() || state.hasAnalogOutputSignal();
		}
	}

	private Wiring() {
	}

	private static boolean hasSocket(ServerLevel level, BlockPos pos, BlockState state, Direction side) {
		return EnergyStorage.SIDED.find(level, pos, state, null, side) != null;
	}

	static Joint joint(ServerLevel level, JarvisDeviceBlockEntity device) {
		return Fixing.of(device.getBlockPos(), device.front(), new Land(level));
	}

	/** The lower half of a machine two blocks high, anything else as it is. */
	static BlockPos foot(ServerLevel level, BlockPos pos) {
		if (!CableNetworks.isThere(level, pos)) return pos;
		BlockState state = level.getBlockState(pos);
		return state.is(StarkBlocks.JARVIS_SERVER) && state.getValue(JarvisServerBlock.HALF) == DoubleBlockHalf.UPPER
				|| state.is(StarkBlocks.STATION) && state.getValue(SuitStationBlock.HALF) == SuitStationBlock.Half.UPPER ? pos.below() : pos;
	}

	/** Where what a machine has is kept, whichever of its blocks that is. */
	static BlockPos machine(ServerLevel level, BlockPos pos) {
		if (!CableNetworks.isThere(level, pos)) return pos;
		BlockState state = level.getBlockState(pos);
		return state.is(StarkBlocks.PLATFORM) ? SuitPlatformBlock.middle(state, pos) : state.is(StarkBlocks.RING) ? SuitRingBlock.middle(state, pos) : state.is(StarkBlocks.POD_STATION) ? PodStationBlock.main(state, pos) : state.is(StarkBlocks.LINE) ? ProductionLineBlock.heart(state, pos) : foot(level, pos);
	}

	/** Whether one of the networks that machine is on goes on where nothing is loaded. */
	static boolean isOpen(ServerLevel level, BlockPos machine) {
		BlockState state = level.getBlockState(machine);
		for (Direction side : Direction.values()) {
			if (state.isAir() || !hasSocket(level, machine, state, side)) continue;
			BlockPos cable = machine.relative(side);
			if (!CableNetworks.isThere(level, cable) || CableNetworks.reach(level, cable) instanceof Reach reach && reach.open()) return true;
		}
		return false;
	}
}
