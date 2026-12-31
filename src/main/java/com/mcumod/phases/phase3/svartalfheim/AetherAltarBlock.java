package com.mcumod.phases.phase3.svartalfheim;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Under the split stone of the Dark Elves: the Aether rests in it. Nobody breaks it. See {@link Aether}. */
public class AetherAltarBlock extends Block {

	/** Whether it looks as if the Aether were there. What it gives only depends on the world. */
	public static final BooleanProperty FULL = BooleanProperty.create("full");
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public AetherAltarBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FULL, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FULL);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer visitor) Aether.touch(visitor, visitor.level(), pos);
		return InteractionResult.SUCCESS;
	}
}
