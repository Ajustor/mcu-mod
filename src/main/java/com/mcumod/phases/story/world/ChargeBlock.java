package com.mcumod.phases.story.world;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.world.VeinBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What HYDRA draws from the Tesseract and does not master: whoever touches it is thrown back. */
public class ChargeBlock extends VeinBlock {

	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);
	private static final float HURT = 5;

	public ChargeBlock(Properties properties, ParticleOptions mote, Voice voice) {
		super(properties, mote, voice);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
		if (!(level instanceof ServerLevel here) || !(entity instanceof LivingEntity one)) return;
		if (!one.hurtServer(here, level.damageSources().lightningBolt(), HURT)) return;
		Vec3 away = one.position().subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1);
		Combat.knock(one, away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away, 1.1, 0.35);
		here.sendParticles(ParticleTypes.ELECTRIC_SPARK, one.getX(), one.getY() + 1, one.getZ(), 24, 0.3, 0.5, 0.3, 0.3);
		here.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.5f, 1.9f);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		super.animateTick(state, level, pos, random);
		if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), (random.nextDouble() - 0.5) * 1.6, (random.nextDouble() - 0.5) * 1.6, (random.nextDouble() - 0.5) * 1.6);
	}
}
