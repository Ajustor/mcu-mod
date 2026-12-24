package com.mcumod.phases.phase3.asgard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A curtain of falling water that never moves nor spreads. One goes through it, and cannot take hold of it. */
public class SeaFallBlock extends Block {

	public SeaFallBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
		return neighbour.is(this) || super.skipRendering(state, neighbour, side);
	}
}
