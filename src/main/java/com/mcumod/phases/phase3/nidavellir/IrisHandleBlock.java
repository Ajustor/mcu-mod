package com.mcumod.phases.phase3.nidavellir;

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

/** Held (right-click kept down), it opens the iris: nobody but its holder stands between the star and the crucible. */
public class IrisHandleBlock extends Block {

	private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

	public IrisHandleBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer holder)) return InteractionResult.SUCCESS;
		if (Nidavellir.isNidavellir(level) && level.getBlockEntity(Nidavellir.CRUCIBLE) instanceof StarCrucibleBlockEntity crucible) crucible.hold(holder);
		return InteractionResult.SUCCESS_SERVER;
	}
}
