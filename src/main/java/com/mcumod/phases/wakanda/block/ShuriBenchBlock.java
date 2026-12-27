package com.mcumod.phases.wakanda.block;

import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A piece of the panther's suit in hand, vibranium in the bag: the piece keeps more of each blow. No screen, one gesture. */
public class ShuriBenchBlock extends Block {

	private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 13, 16);

	public ShuriBenchBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer visitor) visitor.sendOverlayMessage(Component.translatable("message.mcu.bench", VibraniumWeave.price(0)));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof MarkSuitPieceItem piece) || piece.suit() != Phase3Suits.BLACK_PANTHER) return super.useItemOn(stack, state, level, pos, player, hand, hit);
		if (!(level instanceof ServerLevel here) || !(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		int had = VibraniumWeave.of(stack);
		if (had >= VibraniumWeave.MOST) {
			visitor.sendOverlayMessage(Component.translatable("message.mcu.bench_full"));
			return InteractionResult.SUCCESS;
		}
		int price = VibraniumWeave.price(had);
		if (!player.hasInfiniteMaterials()) {
			if (player.getInventory().countItem(Phase1Items.VIBRANIUM_INGOT) < price) {
				visitor.sendOverlayMessage(Component.translatable("message.mcu.bench_missing", price));
				return InteractionResult.SUCCESS;
			}
			player.getInventory().clearOrCountMatchingItems(s -> s.is(Phase1Items.VIBRANIUM_INGOT), false, price, player.inventoryMenu.getCraftSlots());
		}
		stack.set(VibraniumWeave.LEVEL, had + 1);
		visitor.sendOverlayMessage(Component.translatable("message.mcu.bench_done", had + 1, VibraniumWeave.MOST));
		here.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 30, 0.3, 0.1, 0.3, 0.05);
		here.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1.3f);
		here.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 1);
		return InteractionResult.SUCCESS;
	}
}
