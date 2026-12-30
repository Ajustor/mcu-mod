package com.mcumod.phases.phase1.block;

import com.mcumod.phases.phase1.ability.ThorAbilities;
import com.mcumod.phases.phase1.ability.Worthiness;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase1.item.Phase1Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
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

/**
 * Mjolnir stuck in the rock at the bottom of its crater. Unbreakable; only the worthy pull it out. Now and then, when somebody is there to
 * see it, a patch of storm gathers above it: rain, one or two bolts on the hammer, and nothing burns.
 */
public class MjolnirRockBlock extends Block {

	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 7, 16), Block.box(3, 7, 5, 13, 13, 11),
			Block.box(7, 13, 7, 9, 16, 9));

	/** One random tick out of so many: every ten minutes or so. Who is close enough, how high the cloud is, and how often it is drawn. */
	private static final int SELDOM = 9, SEEN = 80, CLOUD = 26, PACE = 3;

	public MjolnirRockBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (random.nextInt(SELDOM) == 0) storm(level, pos);
	}

	/** Unless there is one already, or nobody to see it. */
	public void storm(ServerLevel level, BlockPos pos) {
		if (watched(level, pos) && !level.getBlockTicks().hasScheduledTick(pos, this)) level.scheduleTick(pos, this, PACE);
	}

	private static boolean watched(ServerLevel level, BlockPos pos) {
		return level.hasNearbyAlivePlayer(pos.getX(), pos.getY(), pos.getZ(), SEEN);
	}

	/** It has no memory: it goes on until a bolt was the last one, or everybody left. */
	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (!watched(level, pos)) return;
		double x = pos.getX() + 0.5, y = pos.getY() + CLOUD, z = pos.getZ() + 0.5;
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(x, pos.getY(), z) > SEEN * SEEN) continue;
			level.sendParticles(player, new DustParticleOptions(0x2B303C, 4f), true, false, x, y, z, 14, 4.5, 0.8, 4.5, 0);
			level.sendParticles(player, ParticleTypes.LARGE_SMOKE, true, false, x, y + 0.6, z, 5, 4, 0.6, 4, 0.005);
			level.sendParticles(player, ParticleTypes.FALLING_WATER, true, false, x, y - 1.5, z, 7, 3.5, 0.3, 3.5, 0);
			level.sendParticles(player, ParticleTypes.ELECTRIC_SPARK, true, false, x, pos.getY() + 0.9, z, 2, 0.25, 0.2, 0.25, 0.05);
		}
		if (random.nextInt(25) == 0) level.playSound(null, pos.above(CLOUD / 2), SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, 1.2f, 0.7f);
		if (random.nextInt(70) == 0) {
			LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
			if (bolt != null) {
				bolt.snapTo(x, pos.getY() + 1, z);
				bolt.setVisualOnly(true);
				level.addFreshEntity(bolt);
			}
			if (random.nextInt(5) < 2) return;
		}
		level.scheduleTick(pos, this, PACE);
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
