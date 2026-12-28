package com.mcumod.phases.stark;

import com.mcumod.phases.stark.power.CableNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import team.reborn.energy.api.EnergyStorage;

/** Joins by itself the cables and the machines it touches. It keeps no current: see {@link CableNetworks}. */
public class StarkCableBlock extends PipeBlock implements SimpleWaterloggedBlock {

	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
	/** In pixels, the model is as thick. */
	private static final float WIDTH = 4f;

	public StarkCableBlock(Properties properties) {
		super(WIDTH, properties);
		BlockState state = stateDefinition.any().setValue(WATERLOGGED, false);
		for (BooleanProperty side : PROPERTY_BY_DIRECTION.values()) state = state.setValue(side, false);
		registerDefaultState(state);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN, WATERLOGGED);
	}

	private boolean joins(LevelReader level, BlockPos to, BlockState there, Direction side) {
		return there.is(this) || !there.isAir() && level instanceof Level real && EnergyStorage.SIDED.find(real, to, there, null, side.getOpposite()) != null;
	}

	/** A side whose chunk is not loaded stays as it is. */
	private BlockState joined(Level level, BlockPos pos, BlockState state) {
		for (Direction side : Direction.values()) {
			BlockPos to = pos.relative(side);
			if (CableNetworks.isThere(level, to)) state = state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(level, to, level.getBlockState(to), side));
		}
		return state;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return joined(context.getLevel(), context.getClickedPos(), defaultBlockState())
				.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos from, BlockState neighbour, RandomSource random) {
		if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		return state.setValue(PROPERTY_BY_DIRECTION.get(side), joins(level, from, neighbour, side));
	}

	/** A machine may start or stop taking current on that side and still be the same block. */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, Orientation orientation, boolean moved) {
		super.neighborChanged(state, level, pos, from, orientation, moved);
		BlockState now = joined(level, pos, state);
		if (now != state) level.setBlock(pos, now, Block.UPDATE_ALL);
	}

	/** Also called when only its connections change. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
		super.onPlace(state, level, pos, before, moved);
		if (level instanceof ServerLevel server) CableNetworks.changed(server, pos);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(state, level, pos, moved);
		CableNetworks.removed(level, pos);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return !state.getValue(WATERLOGGED);
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}
}
