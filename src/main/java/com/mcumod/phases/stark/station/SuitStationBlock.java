package com.mcumod.phases.stark.station;

import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.StarkBlocks;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where a suit that goes on its own waits and charges. Two blocks high, as the suit is, so that it can be clicked wherever one looks at it;
 * everything is in the lower one.
 *
 * <ul>
 *   <li>With a piece in the hand: hang it.</li>
 *   <li>With nothing in the hand: step into the suit; or, wearing one with the station empty, out of it and leave it there. Walking onto
 *       the platform does that too.</li>
 *   <li>Crouching with nothing in the hand: take a piece back.</li>
 * </ul>
 */
public class SuitStationBlock extends BaseEntityBlock {

	public enum Half implements StringRepresentable {
		LOWER, UPPER,
		/** Never placed: what holds the suit by a shoulder, for the renderer to move. */
		RIGHT_HOLDER, LEFT_HOLDER;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Where the suit looks. Its column is behind. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final EnumProperty<Half> HALF = EnumProperty.create("half", Half.class);
	/** Height of the platform, in blocks. */
	public static final double FLOOR = 3 / 16.0;

	private static final VoxelShape SUIT = Block.box(3, 3, 4, 13, 33, 12);
	private static final Map<Direction, VoxelShape> SOLID = new EnumMap<>(Direction.class);

	static {
		for (Direction front : Direction.Plane.HORIZONTAL) {
			VoxelShape column = switch (front) {
				case NORTH -> Block.box(5.5, 3, 13, 10.5, 30, 16);
				case SOUTH -> Block.box(5.5, 3, 0, 10.5, 30, 3);
				case WEST -> Block.box(13, 3, 5.5, 16, 30, 10.5);
				default -> Block.box(0, 3, 5.5, 3, 30, 10.5);
			};
			SOLID.put(front, Shapes.or(Block.box(0, 0, 0, 16, 3, 16), column));
		}
	}

	public SuitStationBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.LOWER));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HALF);
	}

	private static boolean isUpper(BlockState state) {
		return state.getValue(HALF) == Half.UPPER;
	}

	private static BlockPos foot(BlockState state, BlockPos pos) {
		return isUpper(state) ? pos.below() : pos;
	}

	private static SuitStationBlockEntity station(BlockState state, BlockGetter level, BlockPos pos) {
		return level.getBlockEntity(foot(state, pos)) instanceof SuitStationBlockEntity station ? station : null;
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
		level.setBlock(pos.above(), state.setValue(HALF, Half.UPPER), Block.UPDATE_ALL);
		if (placer instanceof ServerPlayer player && station(state, level, pos) instanceof SuitStationBlockEntity station) station.belongTo(player);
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

	// ------------------------------------------------------------------------------------------------ shape

	private static VoxelShape part(BlockState state, VoxelShape whole) {
		return isUpper(state) ? whole.move(0, -1, 0) : whole;
	}

	/** The suit can be aimed at when it is there. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		SuitStationBlockEntity station = station(state, level, pos);
		VoxelShape solid = SOLID.get(state.getValue(FACING));
		return part(state, station == null || station.isEmpty() ? solid : Shapes.or(solid, SUIT));
	}

	/** But one walks through it. The lower half has the whole column, like a fence. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return isUpper(state) ? Shapes.empty() : SOLID.get(state.getValue(FACING));
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ what it does

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return isUpper(state) ? null : new SuitStationBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel server ? createTickerHelper(type, StarkBlocks.STATION_ENTITY, (l, pos, s, station) -> station.tick(server))
				: createTickerHelper(type, StarkBlocks.STATION_ENTITY, (l, pos, s, station) -> station.glint(l));
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
		boolean reactor = stack.getItem() instanceof ArcReactorItem;
		if (!reactor && !(stack.getItem() instanceof MarkSuitPieceItem) || !(station(state, level, pos) instanceof SuitStationBlockEntity station)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer server) {
			if (reactor) station.equip(server, hand);
			else station.hang(server, stack);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(station(state, level, pos) instanceof SuitStationBlockEntity station)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer server) station.use(server);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return true;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return station(state, level, pos) instanceof SuitStationBlockEntity station ? station.signal() : 0;
	}
}
