package com.mcumod.phases.phase3.space;

import com.mcumod.phases.phase3.item.Phase3Items;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Fills bottles with oxygen: from the air, or from ice where there is none. A bottle in the hand is put in, an empty hand opens its screen, and takes one out while crouching. */
public class OxygenCompressorBlock extends BaseEntityBlock {

	public static final IntegerProperty BOTTLES = IntegerProperty.create("bottles", 0, OxygenCompressorBlockEntity.PLACES);
	public static final BooleanProperty RUNNING = BooleanProperty.create("running");

	public OxygenCompressorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(BOTTLES, 0).setValue(RUNNING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(BOTTLES, RUNNING);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new OxygenCompressorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, SpaceBlocks.COMPRESSOR_ENTITY, (l, pos, s, machine) -> machine.tick());
	}

	static int ice(ItemStack stack) {
		return stack.is(Items.ICE) ? Oxygen.FULL / 2 : stack.is(Items.PACKED_ICE) ? Oxygen.FULL : stack.is(Items.BLUE_ICE) ? Oxygen.FULL * 4 : 0;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean bottle = stack.is(Phase3Items.OXYGEN_TANK);
		if (!bottle && ice(stack) == 0 || !(level.getBlockEntity(pos) instanceof OxygenCompressorBlockEntity machine)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (bottle) machine.put(server, stack);
		else machine.feed(server, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof OxygenCompressorBlockEntity machine)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown()) machine.take(server);
		else machine.open(server);
		return InteractionResult.SUCCESS_SERVER;
	}
}
