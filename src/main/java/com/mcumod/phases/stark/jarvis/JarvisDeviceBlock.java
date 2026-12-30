package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What is fixed to something and listens to a server through it: see {@link Fixing}. */
public abstract class JarvisDeviceBlock extends BaseEntityBlock {

	/** Where its front looks. It is fixed to what is on the other side. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

	private final Map<Direction, VoxelShape> shapes;

	/** @param shape looking north */
	protected JarvisDeviceBlock(Properties properties, VoxelShape shape) {
		super(properties);
		shapes = Shapes.rotateAll(shape);
	}

	/** The kind of block entity it has. */
	protected abstract BlockEntityType<? extends JarvisDeviceBlockEntity> entity();

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getClickedFace());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	/** On anything it can join a network by, or that would hold a lever; not on another one of these. */
	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		Direction front = state.getValue(FACING);
		BlockPos support = pos.relative(front.getOpposite());
		BlockState there = level.getBlockState(support);
		return !there.isAir() && !(there.getBlock() instanceof JarvisDeviceBlock)
				&& (there.isFaceSturdy(level, support, front) || there.is(StarkBlocks.CABLE) || there.hasBlockEntity() || there.hasAnalogOutputSignal() || there.is(StarkBlocks.JARVIS_SERVER) || there.is(StarkBlocks.STATION) || there.is(StarkBlocks.POD_STATION));
	}

	/** What it is fixed to may join it to a network, or no more. Without it, it falls as a lever does. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos next, BlockState neighbour, RandomSource random) {
		if (side == state.getValue(FACING).getOpposite()) {
			if (!canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
			if (level instanceof ServerLevel server) JarvisBases.changed(server);
		}
		return super.updateShape(state, level, ticks, pos, side, next, neighbour, random);
	}

	/** Also called when it is turned, or shows something else. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
		super.onPlace(state, level, pos, before, moved);
		if (level instanceof ServerLevel server && (!before.is(this) || before.getValue(FACING) != state.getValue(FACING))) JarvisBases.changed(server);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel server && type == entity() ? (l, pos, s, device) -> ((JarvisDeviceBlockEntity) device).tick(server) : null;
	}
}
