package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;

/** The assistant of a base. Two blocks high; everything is in the lower one, which cables join at the back and on both sides. */
public class JarvisServerBlock extends BaseEntityBlock {

	/** What its lamps say. */
	public enum Lamps implements StringRepresentable {
		OFF, ON, RESERVE;

		static Lamps of(ServerState state) {
			return state == ServerState.ON ? ON : state == ServerState.RESERVE ? RESERVE : OFF;
		}

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
	/** Always off in the upper half, which draws nothing. */
	public static final EnumProperty<Lamps> STATE = EnumProperty.create("state", Lamps.class);

	public JarvisServerBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER).setValue(STATE, Lamps.OFF));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF, STATE);
	}

	private static boolean isUpper(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER;
	}

	/** Where everything is. */
	static BlockPos foot(BlockState state, BlockPos pos) {
		return isUpper(state) ? pos.below() : pos;
	}

	private static JarvisServerBlockEntity server(BlockState state, BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(foot(state, pos)) instanceof JarvisServerBlockEntity server ? server : null;
	}

	// ------------------------------------------------------------------------------------------------ one thing of two blocks

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos above = context.getClickedPos().above();
		if (!context.getLevel().isInsideBuildHeight(above.getY()) || !context.getLevel().getBlockState(above).canBeReplaced(context)) return null;
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
		level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
		if (placer instanceof ServerPlayer player && server(state, level, pos) instanceof JarvisServerBlockEntity server) server.belongTo(player);
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos next, BlockState neighbour, RandomSource random) {
		if (side == (isUpper(state) ? Direction.DOWN : Direction.UP) && !(neighbour.is(this) && neighbour.getValue(HALF) != state.getValue(HALF))) return Blocks.AIR.defaultBlockState();
		return super.updateShape(state, level, ticks, pos, side, next, neighbour, random);
	}

	/** Broken from the top in creative mode, or without the tool it takes: the lower half, which has the loot, is not to drop anything. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && isUpper(state) && (player.isCreative() || !player.hasCorrectToolForDrops(state))) {
			BlockPos foot = pos.below();
			BlockState lower = level.getBlockState(foot);
			if (lower.is(this) && !isUpper(lower)) {
				level.setBlock(foot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
				level.levelEvent(player, 2001, foot, Block.getId(lower));
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ what it does

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return isUpper(state) ? null : new JarvisServerBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel here ? createTickerHelper(type, StarkBlocks.JARVIS_SERVER_ENTITY, (l, pos, s, server) -> server.tick(here)) : null;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(server(state, level, pos) instanceof JarvisServerBlockEntity server)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer who)) return InteractionResult.SUCCESS;
		server.open(who);
		return InteractionResult.SUCCESS_SERVER;
	}
}
