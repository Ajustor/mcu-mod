package com.mcumod.phases.stark.station;

import com.mcumod.phases.phase1.item.ArcReactorItem;
import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.power.CableNetworks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.reborn.energy.api.EnergyStorage;

/**
 * One of the twelve blocks of the ramp the pod of the Mark VII stands on. One of them has everything ({@link PodStationBlockEntity}); whatever
 * breaks any of them takes the whole away, and gives it back once.
 *
 * <ul>
 *   <li>With a piece in the hand: put it in the pod.</li>
 *   <li>With nothing in the hand: be told how it is.</li>
 *   <li>Crouching with nothing in the hand: take a piece back.</li>
 * </ul>
 */
public class PodStationBlock extends BaseEntityBlock {

	/** Where it is, from the first corner. */
	public static final IntegerProperty X = IntegerProperty.create("x", 0, PodCells.WIDE - 1), Y = IntegerProperty.create("y", 0, PodCells.TALL - 1), Z = IntegerProperty.create("z", 0, PodCells.WIDE - 1);
	/** The side its doors look to. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	/** What there is of it in each of its blocks, without the pod and with it. */
	private static final Map<Direction, VoxelShape[]> RAMP = new EnumMap<>(Direction.class), FULL = new EnumMap<>(Direction.class);
	/** Seen from above with its front to the north, in pixels from the middle of its foot: the base, what stands behind and on both sides, the pod. */
	private static final double[][] SOLID = {{-15, 0, -15, 15, 4.5, 15}, {-13, 0, 11, 13, 47, 16}, {-16, 0, 1, -13, 40, 13}, {13, 0, 1, 16, 40, 13}};
	private static final double[] POD = {-10, 4.5, -10, 10, 47, 10};

	static {
		for (Direction front : Direction.Plane.HORIZONTAL) {
			VoxelShape ramp = Shapes.empty();
			for (double[] box : SOLID) ramp = Shapes.or(ramp, box(box, front));
			RAMP.put(front, cells(ramp));
			FULL.put(front, cells(Shapes.or(ramp, box(POD, front))));
		}
	}

	/** Turned, and in blocks from the first corner. */
	private static VoxelShape box(double[] b, Direction front) {
		double x1 = b[0], z1 = b[2], x2 = b[3], z2 = b[5];
		for (int turns = front.get2DDataValue() + 2 & 3; turns > 0; turns--) { // a quarter clockwise: x, z becomes -z, x
			double was = x1, end = x2;
			x1 = -z2;
			x2 = -z1;
			z1 = was;
			z2 = end;
		}
		return Shapes.box(1 + x1 / 16, b[1] / 16, 1 + z1 / 16, 1 + x2 / 16, b[4] / 16, 1 + z2 / 16);
	}

	private static VoxelShape[] cells(VoxelShape whole) {
		VoxelShape[] cells = new VoxelShape[PodCells.WIDE * PodCells.WIDE * PodCells.TALL];
		for (int i = 0; i < cells.length; i++) cells[i] = Shapes.join(whole.move(-(i & 1), -(i >> 2), -(i >> 1 & 1)), Shapes.block(), BooleanOp.AND).optimize();
		return cells;
	}

	public PodStationBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(X, 0).setValue(Y, 0).setValue(Z, 0).setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(X, Y, Z, FACING);
	}

	/** The block there is that far from the first corner. */
	static BlockState at(Vec3i from, Direction front) {
		return StarkBlocks.POD_STATION.defaultBlockState().setValue(X, from.getX()).setValue(Y, from.getY()).setValue(Z, from.getZ()).setValue(FACING, front);
	}

	/** Where all of it is kept, for one of its blocks. */
	public static BlockPos main(BlockState state, BlockPos pos) {
		return PodCells.main(pos, state.getValue(X), state.getValue(Y), state.getValue(Z), state.getValue(FACING));
	}

	static boolean isMain(BlockState state) {
		Direction front = state.getValue(FACING);
		return state.getValue(Y) == 0 && state.getValue(X) == PodCells.mainX(front) && state.getValue(Z) == PodCells.mainZ(front);
	}

	/** Null for anything else, and while that is not loaded: nothing is loaded for it. */
	public static PodStationBlockEntity of(Level level, BlockPos pos) {
		if (!CableNetworks.isThere(level, pos)) return null;
		BlockState state = level.getBlockState(pos);
		if (!state.is(StarkBlocks.POD_STATION)) return null;
		BlockPos main = main(state, pos);
		return CableNetworks.isThere(level, main) && level.getBlockEntity(main) instanceof PodStationBlockEntity station ? station : null;
	}

	/** Its sockets are at the back, on both corners. */
	public static void register() {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) ->
				PodCells.isSocket(state.getValue(X), state.getValue(Y), state.getValue(Z), state.getValue(FACING), side) && of(level, pos) instanceof PodStationBlockEntity station ? station.socket(side) : null, StarkBlocks.POD_STATION);
	}

	// ------------------------------------------------------------------------------------------------ one thing of twelve blocks

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && whole(server, state, pos) instanceof PodStationBlockEntity station) station.brokenBy(player);
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Loads what it needs: it goes as a whole. */
	private static PodStationBlockEntity whole(ServerLevel level, BlockState state, BlockPos pos) {
		return level.getBlockEntity(main(state, pos)) instanceof PodStationBlockEntity station ? station : null;
	}

	/** For the one that has everything, its block entity sees to it. */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		if (!isMain(state) && whole(level, state, pos) instanceof PodStationBlockEntity station) station.dismantle(level);
	}

	// ------------------------------------------------------------------------------------------------ shape

	/** The pod can be aimed at, and is in the way, when it is there. */
	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		boolean pod = level.getBlockEntity(main(state, pos)) instanceof PodStationBlockEntity station && station.isPodThere();
		return (pod ? FULL : RAMP).get(state.getValue(FACING))[state.getValue(X) | state.getValue(Z) << 1 | state.getValue(Y) << 2];
	}

	@Override
	protected VoxelShape getOcclusionShape(BlockState state) {
		return Shapes.empty();
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ what it does

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return isMain(state) ? new PodStationBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel server ? createTickerHelper(type, StarkBlocks.POD_STATION_ENTITY, (l, pos, s, station) -> station.tick(server)) : null;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
		boolean reactor = stack.getItem() instanceof ArcReactorItem;
		if (!reactor && !(stack.getItem() instanceof MarkSuitPieceItem) || !(of(level, pos) instanceof PodStationBlockEntity station)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer server) {
			if (reactor) station.equip(server, hand);
			else station.hang(server, stack);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(of(level, pos) instanceof PodStationBlockEntity station)) return InteractionResult.PASS;
		if (player instanceof ServerPlayer server) station.use(server);
		return InteractionResult.SUCCESS;
	}

	@Override
	protected boolean hasAnalogOutputSignal(BlockState state) {
		return state.getValue(Y) == 0;
	}

	@Override
	protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
		return of(level, pos) instanceof PodStationBlockEntity station ? station.signal() : 0;
	}
}
