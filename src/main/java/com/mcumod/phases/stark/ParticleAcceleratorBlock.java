package com.mcumod.phases.stark;

import com.mcumod.phases.phase1.item.Phase1Items;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Makes the new element out of vibranium, diamonds and a great deal of current. The beam itself is drawn by its renderer. */
public class ParticleAcceleratorBlock extends BaseEntityBlock {

	/** 0 at rest, then the quarters of the way, then the element waiting to be taken. */
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, Acceleration.STAGES + 1);
	private static final int[] LIGHT = {0, 5, 8, 11, 14, 9};
	private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 3, 16), box(2, 3, 2, 14, 10, 14), box(0.5, 10, 0.5, 15.5, 14, 15.5));

	public ParticleAcceleratorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
	}

	/** The game leaves a block alone when one crouches with something in the hand: not this one. */
	static void register() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || player.isSpectator()) return InteractionResult.PASS;
			BlockState state = level.getBlockState(hit.getBlockPos());
			ItemStack held = player.getItemInHand(hand);
			if (!state.is(StarkBlocks.ACCELERATOR)) return InteractionResult.PASS;
			return held.isEmpty() ? state.useWithoutItem(level, player, hit) : isIngredient(held) ? state.useItemOn(held, level, player, hand, hit) : InteractionResult.PASS;
		});
	}

	static boolean isIngredient(ItemStack stack) {
		return stack.is(Phase1Items.VIBRANIUM_INGOT) || stack.is(Items.DIAMOND);
	}

	static int light(BlockState state) {
		return LIGHT[state.getValue(STAGE)];
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ParticleAcceleratorBlockEntity(pos, state);
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return createTickerHelper(type, StarkBlocks.ACCELERATOR_ENTITY, level.isClientSide() ? (l, pos, s, machine) -> machine.clientTick() : (l, pos, s, machine) -> machine.tick());
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!isIngredient(stack) || !(level.getBlockEntity(pos) instanceof ParticleAcceleratorBlockEntity machine)) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		machine.put(server, stack);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ParticleAcceleratorBlockEntity machine)) return InteractionResult.PASS;
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;
		if (player.getMainHandItem().isEmpty()) machine.empty(server);
		else machine.tell(server);
		return InteractionResult.SUCCESS_SERVER;
	}
}
