package com.mcumod.phases.phase1.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * What put suits on before the suit-up platform. Those left in a world no longer do anything but give back the armour that hangs there: to
 * whoever uses them, or to the ground when they are broken.
 */
public class ArmorGantryBlock extends BaseEntityBlock {

	public ArmorGantryBlock(Properties properties) {
		super(properties);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new ArmorGantryBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ArmorGantryBlockEntity gantry)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		gantry.giveBack((ServerPlayer) player);
		((ServerPlayer) player).sendOverlayMessage(Component.translatable("message.mcu.gantry_replaced"));
		return InteractionResult.SUCCESS_SERVER;
	}
}
