package com.mcumod.phases.stark.platform;

import com.mcumod.core.suit.PlatformCells;
import com.mcumod.core.suit.RingWalk;
import com.mcumod.phases.stark.StarkBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Which blocks of a floor a machine takes the place of. */
public enum FloorPlan {

	PLATFORM(PlatformCells.COUNT, PlatformCells.MIDDLE, "missing") {
		@Override
		public Block block() {
			return StarkBlocks.PLATFORM;
		}

		@Override
		BlockPos cell(BlockPos middle, Direction facing, int index) {
			return middle.offset(PlatformCells.x(index), 0, PlatformCells.z(index));
		}

		@Override
		BlockState block(Direction facing, int index) {
			return StarkBlocks.PLATFORM.defaultBlockState().setValue(SuitPlatformBlock.FACING, facing)
					.setValue(SuitPlatformBlock.X, PlatformCells.x(index) + PlatformCells.REACH).setValue(SuitPlatformBlock.Z, PlatformCells.z(index) + PlatformCells.REACH);
		}

		@Override
		BlockPos middle(BlockState state, BlockPos pos) {
			return state.is(StarkBlocks.PLATFORM) ? SuitPlatformBlock.middle(state, pos) : null;
		}
	},
	RING(RingWalk.CELLS, RingWalk.CELLS / 2, "ring_missing") {
		@Override
		public Block block() {
			return StarkBlocks.RING;
		}

		@Override
		BlockPos cell(BlockPos middle, Direction facing, int index) {
			int x = index % RingWalk.WIDTH - RingWalk.WIDTH / 2, z = index / RingWalk.WIDTH - RingWalk.LENGTH / 2, turns = SuitPlatformBlock.quarters(facing);
			return middle.offset(PlatformCells.turnedX(x, z, turns), 0, PlatformCells.turnedZ(x, z, turns));
		}

		@Override
		BlockState block(Direction facing, int index) {
			return StarkBlocks.RING.defaultBlockState().setValue(SuitRingBlock.FACING, facing).setValue(SuitRingBlock.X, index % RingWalk.WIDTH).setValue(SuitRingBlock.Z, index / RingWalk.WIDTH);
		}

		@Override
		BlockPos middle(BlockState state, BlockPos pos) {
			return state.is(StarkBlocks.RING) ? SuitRingBlock.middle(state, pos) : null;
		}
	};

	private final int count, heart;
	/** Of what is said when there is a hole in the floor. */
	final String missing;

	FloorPlan(int count, int heart, String missing) {
		this.count = count;
		this.heart = heart;
		this.missing = missing;
	}

	public abstract Block block();

	/** Where that one is, around the middle one. */
	abstract BlockPos cell(BlockPos middle, Direction facing, int index);

	/** What stands there. */
	abstract BlockState block(Direction facing, int index);

	/** Where all of it is kept, for one of its blocks; null for any other. */
	abstract BlockPos middle(BlockState state, BlockPos pos);

	public int count() {
		return count;
	}

	/** Number of the middle one. */
	int heart() {
		return heart;
	}
}
