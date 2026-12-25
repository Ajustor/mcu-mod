package com.mcumod.phases.phase1.block;

import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Mjolnir stuck in the rock at the bottom of its crater. Unbreakable; only the worthy pull it out. */
public class MjolnirRockBlock extends Block {

	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 7, 16), Block.box(3, 7, 5, 13, 13, 11),
			Block.box(7, 13, 7, 9, 16, 9));

	public MjolnirRockBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
		if (HeroPowers.refuses(player, ThorAbilities.PATH)) return InteractionResult.SUCCESS_SERVER;
		if (!Worthiness.isWorthy(player)) {
			serverPlayer.sendOverlayMessage(Component.translatable("message.mcu.not_worthy"));
			level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5f, 0.6f);
			return InteractionResult.SUCCESS_SERVER;
		}
		level.setBlockAndUpdate(pos, Blocks.COBBLESTONE_SLAB.defaultBlockState());
		serverPlayer.getInventory().placeItemBackInInventory(new ItemStack(Phase1Items.MJOLNIR), Prediction.SERVER_ONLY);
		HeroPowers.grantPath(serverPlayer, ThorAbilities.PATH);
		server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 80, 0.6, 0.8, 0.6, 0.4);
		level.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.5f, 1f);
		return InteractionResult.SUCCESS_SERVER;
	}
}
