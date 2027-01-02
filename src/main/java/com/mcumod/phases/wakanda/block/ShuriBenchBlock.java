package com.mcumod.phases.wakanda.block;

import com.mcumod.phases.phase1.item.MarkSuitPieceItem;
import com.mcumod.phases.phase1.item.Phase1Items;
import com.mcumod.phases.phase3.item.Phase3Suits;
import com.mcumod.phases.stark.StarkItems;
import com.mcumod.phases.wakanda.dome.BaseDomes;
import com.mcumod.phases.wakanda.item.VibraniumWeave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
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

/**
 * A piece of the panther's suit in hand, vibranium in the bag: the piece keeps more of each blow. An arc reactor in hand, a Stark circuit and a
 * good deal of vibranium: a generator for a dome of one's own. One gesture, or its screen for whoever comes with anything else.
 */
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
		if (!level.isClientSide()) player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BenchMenu(id, inventory, ContainerLevelAccess.create(level, pos)), getName()));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (stack.is(Phase1Items.ARC_REACTOR)) {
			if (level instanceof ServerLevel here && player instanceof ServerPlayer visitor) assemble(here, pos, visitor, stack);
			return InteractionResult.SUCCESS;
		}
		if (!(stack.getItem() instanceof MarkSuitPieceItem piece) || piece.suit() != Phase3Suits.BLACK_PANTHER) return super.useItemOn(stack, state, level, pos, player, hand, hit);
		if (!(level instanceof ServerLevel here) || !(player instanceof ServerPlayer visitor)) return InteractionResult.SUCCESS;
		int had = VibraniumWeave.of(stack);
		if (had >= VibraniumWeave.MOST) {
			visitor.sendOverlayMessage(Component.translatable("message.mcu.bench_full"));
			return InteractionResult.SUCCESS;
		}
		if (!pays(visitor, VibraniumWeave.price(had))) return InteractionResult.SUCCESS;
		stack.set(VibraniumWeave.LEVEL, had + 1);
		visitor.sendOverlayMessage(Component.translatable("message.mcu.bench_done", had + 1, VibraniumWeave.MOST));
		works(here, pos);
		return InteractionResult.SUCCESS;
	}

	/** In ingots, all of them or none. */
	private static boolean pays(ServerPlayer player, int price) {
		if (player.hasInfiniteMaterials()) return true;
		if (player.getInventory().countItem(Phase1Items.VIBRANIUM_INGOT) < price) {
			player.sendOverlayMessage(Component.translatable("message.mcu.bench_missing", price));
			return false;
		}
		player.getInventory().clearOrCountMatchingItems(s -> s.is(Phase1Items.VIBRANIUM_INGOT), false, price, player.inventoryMenu.getCraftSlots());
		return true;
	}

	/** The reactor starts the generator, and stays in its making: it takes another one to feed it. */
	private static void assemble(ServerLevel here, BlockPos pos, ServerPlayer player, ItemStack reactor) {
		if (!player.hasInfiniteMaterials()) {
			var bag = player.getInventory();
			if (bag.countItem(StarkItems.STARK_CIRCUIT) < 1 || bag.countItem(Phase1Items.VIBRANIUM_INGOT) < BaseDomes.INGOTS) {
				player.sendOverlayMessage(Component.translatable("message.mcu.bench_dome_missing", BaseDomes.INGOTS));
				return;
			}
			bag.clearOrCountMatchingItems(s -> s.is(StarkItems.STARK_CIRCUIT), false, 1, player.inventoryMenu.getCraftSlots());
		}
		if (!pays(player, BaseDomes.INGOTS)) return;
		reactor.consume(1, player);
		player.getInventory().placeItemBackInInventory(new ItemStack(BaseDomes.ITEM), Prediction.SERVER_ONLY);
		player.sendOverlayMessage(Component.translatable("message.mcu.bench_dome_done"));
		works(here, pos);
	}

	static void works(ServerLevel here, BlockPos pos) {
		here.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 30, 0.3, 0.1, 0.3, 0.05);
		here.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1.3f);
		here.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 1);
	}
}
