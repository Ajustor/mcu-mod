package com.mcumod.phases.stark;

import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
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

/** Makes current out of an arc reactor. The reactor goes in at the front, palladium after it for those that burn some. */
public class ArcGeneratorBlock extends BaseEntityBlock {

	/** Where the housing of the reactor is. Current comes out of all the other sides. */
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty REACTOR = ReactorBay.REACTOR;
	/** It can give current, whether somebody takes it or not. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public ArcGeneratorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(REACTOR, 0).setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, REACTOR, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ArcGeneratorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, StarkBlocks.GENERATOR_ENTITY, (l, pos, s, machine) -> machine.tick());
	}

	/** A reactor to put in, or the palladium one of them burns. */
	public static boolean takes(ItemStack stack) {
		return Phase1Items.reactors().contains(stack.getItem()) || stack.is(Phase1Items.PALLADIUM_INGOT);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean reactor = Phase1Items.reactors().contains(stack.getItem());
		if (!reactor && !stack.is(Phase1Items.PALLADIUM_INGOT) || !(level.getBlockEntity(pos) instanceof ArcGeneratorBlockEntity machine)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (reactor) machine.swap(server, hand, Phase1Items.reactors().indexOf(stack.getItem()) + 1);
		else machine.feed(server, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ArcGeneratorBlockEntity machine)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown()) machine.swap(server, InteractionHand.MAIN_HAND, 0);
		else machine.tell(server);
		return InteractionResult.SUCCESS_SERVER;
	}
}
