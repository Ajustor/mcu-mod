package com.mcumod.phases.stark.platform;

import com.mcumod.core.suit.PlatformCells;
import com.mcumod.core.suit.RingWalk;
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
import net.minecraft.world.phys.BlockHitResult;
import team.reborn.energy.api.EnergyStorage;

/** The walkway of the ring: 3 by 9 blocks of a floor, level with it. The ring itself is nothing to bump into. */
public class SuitRingBlock extends BaseEntityBlock {

	/** Where it is on the walkway, seen from the entrance. */
	public static final IntegerProperty X = IntegerProperty.create("x", 0, RingWalk.WIDTH - 1), Z = IntegerProperty.create("z", 0, RingWalk.LENGTH - 1);
	/** The side of the entrance. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

	public SuitRingBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(X, RingWalk.WIDTH / 2).setValue(Z, RingWalk.LENGTH / 2).setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(X, Z, FACING);
	}

	static boolean isMiddle(BlockState state) {
		return state.getValue(X) == RingWalk.WIDTH / 2 && state.getValue(Z) == RingWalk.LENGTH / 2;
	}

	/** Where all of it is kept, for one of its blocks. */
	public static BlockPos middle(BlockState state, BlockPos pos) {
		int x = RingWalk.WIDTH / 2 - state.getValue(X), z = RingWalk.LENGTH / 2 - state.getValue(Z), turns = SuitPlatformBlock.quarters(state.getValue(FACING));
		return pos.offset(PlatformCells.turnedX(x, z, turns), 0, PlatformCells.turnedZ(x, z, turns));
	}

	/** Null for anything else, and while its middle is not loaded: nothing is loaded for it. */
	public static SuitRingBlockEntity of(Level level, BlockPos pos) {
		if (!CableNetworks.isThere(level, pos)) return null;
		BlockState state = level.getBlockState(pos);
		if (!state.is(StarkBlocks.RING)) return null;
		BlockPos middle = middle(state, pos);
		return CableNetworks.isThere(level, middle) && level.getBlockEntity(middle) instanceof SuitRingBlockEntity ring ? ring : null;
	}

	/** Its current goes in by all of its blocks, on every side but the top. */
	public static void register() {
		EnergyStorage.SIDED.registerForBlocks((level, pos, state, entity, side) -> {
			MachineBuffer.Owner ring = side == Direction.UP ? null : of(level, pos);
			return ring == null ? null : ring.power();
		}, StarkBlocks.RING);
	}

	// ------------------------------------------------------------------------------------------------ one thing of 27 blocks

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (level instanceof ServerLevel server && whole(server, state, pos) instanceof SuitRingBlockEntity ring) ring.brokenBy(player);
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** Loads what it needs: nothing of the floor may be lost. */
	private static SuitRingBlockEntity whole(ServerLevel level, BlockState state, BlockPos pos) {
		return level.getBlockEntity(middle(state, pos)) instanceof SuitRingBlockEntity ring ? ring : null;
	}

	/** For the middle one, its block entity sees to it. */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
		if (!isMiddle(state) && whole(level, state, pos) instanceof SuitRingBlockEntity ring) ring.dismantle(level, pos);
	}

	/** A moment later: the same blast would take the floor that is given back. */
	@Override
	protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, java.util.function.BiConsumer<ItemStack, BlockPos> drops) {
		if (explosion.getBlockInteraction() != Explosion.BlockInteraction.TRIGGER_BLOCK) level.scheduleTick(pos, this, 1);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (whole(level, state, pos) instanceof SuitRingBlockEntity ring) ring.dismantle(level, pos);
		else level.removeBlock(pos, false);
	}

	// ------------------------------------------------------------------------------------------------ what it does

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return isMiddle(state) ? new SuitRingBlockEntity(pos, state) : null;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level instanceof ServerLevel server ? createTickerHelper(type, StarkBlocks.RING_ENTITY, (l, pos, s, ring) -> ring.tick(server))
				: createTickerHelper(type, StarkBlocks.RING_ENTITY, (l, pos, s, ring) -> ring.follow());
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!DresserBlockEntity.takes(stack) || !(of(level, pos) instanceof SuitRingBlockEntity ring)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		return ring.hang(player, stack) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	/** Crouching, one takes back what hangs there, from beside it. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!player.isShiftKeyDown() || !(of(level, pos) instanceof SuitRingBlockEntity ring)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		return ring.unhang(server) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}
}
