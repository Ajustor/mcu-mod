package com.mcumod.phases.phase3.knowhere;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A young shoot in its pot, with arms and a face. It dances as soon as there is music. */
public class DancingSaplingBlock extends Block {

	/** 0: still; then one step after the other. */
	public static final IntegerProperty STEP = IntegerProperty.create("step", 0, 4);
	private static final int BEAT = 6;
	private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 14, 11);

	public DancingSaplingBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(STEP, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STEP);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	/** Asked for by {@link Mixtape} when a tape plays nearby; from then on it goes on by itself. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		boolean music = Mixtape.isHeard(level, pos);
		int step = music ? state.getValue(STEP) % 4 + 1 : 0;
		if (step != state.getValue(STEP)) level.setBlock(pos, state.setValue(STEP, step), Block.UPDATE_CLIENTS);
		if (music) level.scheduleTick(pos, this, BEAT);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer one) {
			one.sendOverlayMessage(Component.translatable("message.mcu.dancing_sapling"));
			level.playSound(null, pos, SoundEvents.CHERRY_SAPLING_PLACE, SoundSource.BLOCKS, 0.8f, 1.7f);
		}
		return InteractionResult.SUCCESS;
	}
}
