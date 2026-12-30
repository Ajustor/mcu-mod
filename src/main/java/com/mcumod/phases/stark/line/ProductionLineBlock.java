package com.mcumod.phases.stark.line;

import com.mcumod.core.suit.LineCells;
import com.mcumod.core.suit.LineRig;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.platform.SuitPlatformBlock;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.MachineBuffer;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;
import team.reborn.energy.api.EnergyStorage;

/**
 * One of the 30 blocks of the production line of suits. Each knows where the heart is, and that one has everything. Whatever breaks one of them
 * takes the whole machine away, and gives back what was in it.
 *
 * <ul>
 *   <li>On what stands on the stand, once nothing is made any more: take the suit, or one piece of it while crouching.</li>
 *   <li>Anywhere else: see what it can make, and have it made.</li>
 * </ul>
 */
public class ProductionLineBlock extends BaseEntityBlock {

	/** Where it is in the machine, as {@link LineCells} counts, x from 0. */
	public static final IntegerProperty X = IntegerProperty.create("x", 0, LineCells.LONG - 1), Y = IntegerProperty.create("y", 0, LineCells.HIGH - 1), Z = IntegerProperty.create("z", 0, LineCells.DEEP - 1);
	/** The side one works from. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	/** By index, by quarter turns, then without and with a suit. */
	private static final VoxelShape[][][] SHAPES = new VoxelShape[LineCells.COUNT][4][2];

	static {
		for (int i = 0; i < LineCells.COUNT; i++) for (int turn = 0; turn < 4; turn++) for (int suit = 0; suit < 2; suit++) {
			VoxelShape shape = Shapes.empty();
			for (float[] box : LineCells.shape(i, turn, suit == 1)) shape = Shapes.or(shape, Block.box(box[0], box[1], box[2], box[3], box[4], box[5]));
			SHAPES[i][turn][suit] = shape.optimize();
		}
	}

	public ProductionLineBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(X, LineCells.REACH).setValue(Y, 0).setValue(Z, 1).setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(X, Y, Z, FACING);
	}

	static BlockState state(int index, Direction facing) {
		return StarkBlocks.LINE.defaultBlockState().setValue(FACING, facing).setValue(X, LineCells.x(index) + LineCells.REACH).setValue(Y, LineCells.y(index)).setValue(Z, LineCells.z(index));
	}

	private static int index(BlockState state) {
		return LineCells.index(state.getValue(X) - LineCells.REACH, state.getValue(Y), state.getValue(Z));
	}

	/** Where that one of its blocks is, from the heart. */
	static BlockPos cell(BlockPos heart, int index, Direction facing) {
		int turn = SuitPlatformBlock.quarters(facing);
		return heart.offset(LineCells.alongX(index, turn), LineCells.y(index), LineCells.alongZ(index, turn));
	}

	/** Where all of it is kept, for one of its blocks. */
	public static BlockPos heart(BlockState state, BlockPos pos) {
		return pos.subtract(cell(BlockPos.ZERO, index(state), state.getValue(FACING)));
	}

	/** Null for anything else, and while its heart is not loaded: nothing is loaded for it. */
	public static ProductionLineBlockEntity of(Level level, BlockPos pos) {
		if (!CableNetworks.isThere(level, pos)) return null;
		BlockState state = level.getBlockState(pos);
		if (!state.is(StarkBlocks.LINE)) return null;
		BlockPos heart = heart(state, pos);
		return CableNetworks.isThere(level, heart) && level.getBlockEntity(heart) instanceof ProductionLineBlockEntity line ? line : null;
	}

	/** Its current goes in by all of its blocks, on every side but the top. */
	public static void register() {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) -> {
			MachineBuffer.Owner line = side == Direction.UP ? null : of(level, pos);
			return line == null ? null : line.power();
		}, StarkBlocks.LINE);
	}

	// ------------------------------------------------------------------------------------------------ one thing of 30 blocks

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && whole(server, state, pos) instanceof ProductionLineBlockEntity line) line.brokenBy(player);
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Loads what it needs: nothing that is in there may be lost. */
	private static ProductionLineBlockEntity whole(ServerLevel level, BlockState state, BlockPos pos) {
		return level.getBlockEntity(heart(state, pos)) instanceof ProductionLineBlockEntity line ? line : null;
	}

	/** For the heart, its block entity sees to it. */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		if (index(state) != LineCells.HEART && whole(level, state, pos) instanceof ProductionLineBlockEntity line) line.dismantle(level, pos);
	}

	/** A moment later, all at once: the same blast would take what is given back. */
	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops) {
		if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) level.scheduleTick(pos, this, 1);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (whole(level, state, pos) instanceof ProductionLineBlockEntity line) line.dismantle(level, pos);
		else level.removeBlock(pos, false);
	}

	// ------------------------------------------------------------------------------------------------ shape

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		boolean suit = state.getValue(X) <= 1 && level.getBlockEntity(heart(state, pos)) instanceof ProductionLineBlockEntity line && !line.isEmpty();
		return SHAPES[index(state)][SuitPlatformBlock.quarters(state.getValue(FACING))][suit ? 1 : 0];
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
		return index(state) == LineCells.HEART ? new ProductionLineBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel server ? createTickerHelper(type, StarkBlocks.LINE_ENTITY, (l, pos, s, line) -> line.tick(server))
				: createTickerHelper(type, StarkBlocks.LINE_ENTITY, (l, pos, s, line) -> line.follow());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(of(level, pos) instanceof ProductionLineBlockEntity line)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		return line.use(server, isAtStand(line, hit.getLocation())) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}

	private static boolean isAtStand(ProductionLineBlockEntity line, Vec3 at) {
		Vector3f rig = at.subtract(line.middle()).toVector3f().rotateY(SuitPlatformBlock.quarters(line.facing()) * (float) Math.PI / 2f);
		return rig.x < LineRig.END - 0.1f;
	}
}
