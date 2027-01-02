package com.mcumod.phases.phase3.nidavellir;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Where the light of the star falls. Click with a material to put it in, or for its screen; crouch with an empty hand to take everything back. */
public class StarCrucibleBlock extends BaseEntityBlock {

	public static final int EMPTY = 0, FILLED = 1, MOLTEN = 2;
	public static final IntegerProperty FILL = IntegerProperty.create("fill", EMPTY, MOLTEN);

	public StarCrucibleBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FILL, EMPTY));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FILL);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new StarCrucibleBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide() ? null : createTickerHelper(type, NidavellirBlocks.CRUCIBLE_ENTITY, StarCrucibleBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof StarCrucibleBlockEntity crucible)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!StarCrucibleBlockEntity.isMaterial(stack.getItem())) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer smith)) return InteractionResult.SUCCESS;
		crucible.put(smith, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof StarCrucibleBlockEntity crucible)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer smith)) return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown()) crucible.empty(smith);
		else crucible.open(smith);
		return InteractionResult.SUCCESS_SERVER;
	}
}
