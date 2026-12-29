package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Gives redstone on all its sides, as a server tells it to. Like a lever, it also goes through the block it is fixed to. */
public class JarvisRelayBlock extends JarvisDeviceBlock {

	/** It gives some; how much is in the block entity. */
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	public JarvisRelayBlock(Properties properties) {
		super(properties, Block.box(5, 4, 12, 11, 12, 16));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POWERED);
	}

	@Override
	protected BlockEntityType<? extends JarvisDeviceBlockEntity> entity() {
		return StarkBlocks.JARVIS_RELAY_ENTITY;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new JarvisRelayBlockEntity(pos, state);
	}

	// ------------------------------------------------------------------------------------------------ redstone

	@Override
	protected boolean isSignalSource(BlockState state) {
		return true;
	}

	@Override
	protected int ownSignal(BlockState state, BlockGetter level, BlockPos pos) {
		return state.getValue(POWERED) && level.getBlockEntity(pos) instanceof JarvisRelayBlockEntity relay ? relay.signal().strength() : 0;
	}

	@Override
	protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
		return direction == state.getValue(FACING) ? ownSignal(state, level, pos) : 0;
	}

	/** Whatever it gives has changed. */
	static void tellNeighbours(Level level, BlockPos pos, BlockState state) {
		level.updateNeighborsAt(pos, state.getBlock(), null);
		level.updateNeighborsAt(pos.relative(state.getValue(FACING).getOpposite()), state.getBlock(), null);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
		super.affectNeighborsAfterRemoval(state, level, pos, moved);
		if (!moved && state.getValue(POWERED)) tellNeighbours(level, pos, state);
	}

	// ------------------------------------------------------------------------------------------------ by hand

	/** Only for what others may add to it: see {@link RelayOutput#click}. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayer who && level.getBlockEntity(pos) instanceof JarvisRelayBlockEntity relay && relay.click(who, stack)) return InteractionResult.SUCCESS_SERVER;
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}
}
