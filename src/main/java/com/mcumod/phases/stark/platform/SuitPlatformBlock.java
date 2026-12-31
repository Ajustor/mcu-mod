package com.mcumod.phases.stark.platform;

import com.mcumod.core.suit.PlatformCells;
import com.mcumod.phases.stark.StarkBlocks;
import com.mcumod.phases.stark.power.CableNetworks;
import com.mcumod.phases.stark.power.MachineBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import team.reborn.energy.api.EnergyStorage;

/**
 * One of the 25 blocks of the suit-up platform, which took the place of a floor. Each knows where the middle one is, and that one has
 * everything: the floor that was there, the armour, the current. Whatever breaks one of them gives the whole floor back.
 *
 * <ul>
 *   <li>With a piece in the hand: put it under the glass.</li>
 *   <li>With nothing in the hand, standing in the middle: put the suit on, or take it off.</li>
 *   <li>Crouching with nothing in the hand: take a piece back; in the middle, the arc reactor out of one's own chest.</li>
 * </ul>
 */
public class SuitPlatformBlock extends BaseEntityBlock {

	/** Where it is in the platform, the middle being 2, 2. */
	public static final IntegerProperty X = IntegerProperty.create("x", 0, PlatformCells.SIDE - 1), Z = IntegerProperty.create("z", 0, PlatformCells.SIDE - 1);
	/** The side of the entrance and of the glass, which the wearer looks towards. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	/** In a corner: its hatch is apart and its rack still down, one falls into it. */
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

	private static final VoxelShape BOTTOM = Block.box(0, 0, 0, 16, 1, 16);
	private static final VoxelShape[] PITS = new VoxelShape[4];

	static {
		// Each hatch is half a pixel nearer to the middle than its block.
		for (int i = 0; i < 4; i++) {
			double x = (i & 1) == 0 ? 2 : 1, z = (i & 2) == 0 ? 2 : 1;
			PITS[i] = Shapes.join(Shapes.block(), Block.box(x, 1, z, x + 13, 16, z + 13), BooleanOp.ONLY_FIRST);
		}
	}

	public SuitPlatformBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(X, PlatformCells.REACH).setValue(Z, PlatformCells.REACH).setValue(FACING, Direction.NORTH).setValue(OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(X, Z, FACING, OPEN);
	}

	/** Quarter turns from the way its rig looks. */
	public static int quarters(Direction facing) {
		return facing.get2DDataValue() + 2 & 3;
	}

	static boolean isMiddle(BlockState state) {
		return state.getValue(X) == PlatformCells.REACH && state.getValue(Z) == PlatformCells.REACH;
	}

	/** Where all of it is kept, for one of its blocks. */
	public static BlockPos middle(BlockState state, BlockPos pos) {
		return pos.offset(PlatformCells.REACH - state.getValue(X), 0, PlatformCells.REACH - state.getValue(Z));
	}

	/** Null for anything else, and while its middle is not loaded: nothing is loaded for it. */
	public static SuitPlatformBlockEntity of(Level level, BlockPos pos) {
		if (!CableNetworks.isThere(level, pos)) return null;
		BlockState state = level.getBlockState(pos);
		if (!state.is(StarkBlocks.PLATFORM)) return null;
		BlockPos middle = middle(state, pos);
		return CableNetworks.isThere(level, middle) && level.getBlockEntity(middle) instanceof SuitPlatformBlockEntity platform ? platform : null;
	}

	/** Its current goes in by all of its blocks, on every side but the top. */
	public static void register() {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) -> {
			MachineBuffer.Owner platform = side == Direction.UP ? null : of(level, pos);
			return platform == null ? null : platform.power();
		}, StarkBlocks.PLATFORM);
	}

	// ------------------------------------------------------------------------------------------------ one thing of 25 blocks

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && whole(server, state, pos) instanceof SuitPlatformBlockEntity platform) platform.brokenBy(player);
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Loads what it needs: nothing of the floor may be lost. */
	private static SuitPlatformBlockEntity whole(ServerLevel level, BlockState state, BlockPos pos) {
		return level.getBlockEntity(middle(state, pos)) instanceof SuitPlatformBlockEntity platform ? platform : null;
	}

	/** For the middle one, its block entity sees to it. */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		if (!isMiddle(state) && whole(level, state, pos) instanceof SuitPlatformBlockEntity platform) platform.dismantle(level, pos);
	}

	/** A moment later: the same blast would take the floor that is given back. */
	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, java.util.function.BiConsumer<ItemStack, BlockPos> drops) {
		if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) level.scheduleTick(pos, this, 1);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (whole(level, state, pos) instanceof SuitPlatformBlockEntity platform) platform.dismantle(level, pos);
		else level.removeBlock(pos, false);
	}

	// ------------------------------------------------------------------------------------------------ shape

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return state.getValue(OPEN) ? PITS[(state.getValue(X) == 0 ? 0 : 1) | (state.getValue(Z) == 0 ? 0 : 2)] : Shapes.block();
	}

	/** What is fixed to it stays there while a hatch is open. */
	@Override
	protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
		return Shapes.block();
	}

	/** Light goes into its pits, its ring and its glass, and no further down. */
	@Override
	protected VoxelShape getOcclusionShape(BlockState state) {
		return BOTTOM;
	}

	@Override
	protected boolean useShapeForLightOcclusion(BlockState state) {
		return true;
	}

	@Override
	protected boolean skipRendering(BlockState state, BlockState next, Direction side) {
		return next.is(this) || super.skipRendering(state, next, side);
	}

	// ------------------------------------------------------------------------------------------------ what it does

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return isMiddle(state) ? new SuitPlatformBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel server ? createTickerHelper(type, StarkBlocks.PLATFORM_ENTITY, (l, pos, s, platform) -> platform.tick(server))
				: createTickerHelper(type, StarkBlocks.PLATFORM_ENTITY, (l, pos, s, platform) -> platform.follow());
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!SuitPlatformBlockEntity.takes(stack) || !(of(level, pos) instanceof SuitPlatformBlockEntity platform)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		return platform.hang(player, stack) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(of(level, pos) instanceof SuitPlatformBlockEntity platform)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		boolean done = player.isShiftKeyDown() ? platform.unhang(server) || platform.tryRemoveReactor(server) : platform.tryStart(server);
		return done ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}
}
