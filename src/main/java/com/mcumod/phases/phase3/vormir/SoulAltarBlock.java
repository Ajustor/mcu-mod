package com.mcumod.phases.phase3.vormir;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** At the edge of the summit of Vormir. Using it says what it would take; crouching as well, one accepts. */
public class SoulAltarBlock extends Block {

	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public SoulAltarBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer visitor) SoulSacrifice.ask(visitor, visitor.level(), pos);
		return InteractionResult.SUCCESS;
	}
}
