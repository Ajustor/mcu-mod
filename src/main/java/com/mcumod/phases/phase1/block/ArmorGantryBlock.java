package com.mcumod.phases.phase1.block;

import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Armor gantry platform. v1.0 is a single block the player stands ON (the arms are rendered above it by the
 * block entity renderer); a multi-block frame is a later visual upgrade that will not change this logic.
 *
 * <ul>
 *   <li>Right-click with a Mark piece: hang it on the rack.</li>
 *   <li>Right-click empty-handed while standing on it: start assembly (rack full) or disassembly (suit worn).</li>
 *   <li>Sneak + right-click empty-handed from the side: take a piece back from the rack.</li>
 *   <li>Sneak + right-click empty-handed while standing on it: remove the arc reactor from your chest (workshop operation).</li>
 * </ul>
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
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide()
				? createTickerHelper(type, Phase1Blocks.ARMOR_GANTRY_ENTITY, ArmorGantryBlockEntity::clientTick)
				: createTickerHelper(type, Phase1Blocks.ARMOR_GANTRY_ENTITY, ArmorGantryBlockEntity::serverTick);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ArmorGantryBlockEntity gantry)) return InteractionResult.PASS;
		if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(stack.getItem() instanceof MarkSuitPieceItem)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		return gantry.hang(stack) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof ArmorGantryBlockEntity gantry)) return InteractionResult.PASS;
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		ServerPlayer serverPlayer = (ServerPlayer) player;
		if (player.isShiftKeyDown()) {
			if (gantry.unhang(serverPlayer)) return InteractionResult.SUCCESS_SERVER;
			return gantry.tryRemoveReactor(serverPlayer) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
		}
		return gantry.tryStart(serverPlayer) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}
}
