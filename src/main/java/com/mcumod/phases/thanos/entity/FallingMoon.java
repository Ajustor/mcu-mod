package com.mcumod.phases.thanos.entity;

import com.mcumod.core.combat.Combat;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A piece of the dead moon, called down on a circle that says where. No block is missing above, none is hit below. */
public class FallingMoon extends Entity {

	private static final double HIGH = 46;
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(FallingMoon.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> FALLS = SynchedEntityData.defineId(FallingMoon.class, EntityDataSerializers.INT);
	private Thanos owner;
	private Vec3 mark = Vec3.ZERO;

	public FallingMoon(EntityType<? extends FallingMoon> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** @param in ticks before it is down */
	static void call(ServerLevel level, Thanos by, Vec3 mark, int in, float size) {
		FallingMoon one = new FallingMoon(ThanosEntities.FALLING_MOON, level);
		one.owner = by;
		one.mark = mark;
		one.entityData.set(SIZE, size);
		one.entityData.set(FALLS, in);
		one.snapTo(mark.x, mark.y + HIGH, mark.z, by.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(one);
	}

	public float size() {
		return entityData.get(SIZE);
	}

	/** From 0, when it leaves the sky, to 1. */
	public float done(float age) {
		return Math.clamp(age / entityData.get(FALLS), 0f, 1f);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SIZE, 1f);
		builder.define(FALLS, ThanosRules.MOON_SIGN);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		double wide = ThanosRules.ROCK_WIDE * size(), t = done(tickCount);
		if (tickCount % 4 == 0) for (int i = 0; i < 16; i++) {
			double angle = Math.PI * i / 8;
			level.sendParticles(new DustParticleOptions(0xD9D2C0, 0.8f + 0.6f * (float) t), true, true, mark.x + Math.cos(angle) * wide, mark.y + 0.12, mark.z + Math.sin(angle) * wide, 1, 0, 0, 0, 0);
		}
		setPos(mark.x, mark.y + HIGH * (1 - t * t), mark.z);
		if (t < 1) return;
		level.sendParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 0.6, mark.z, 2, 0.5, 0.2, 0.5, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mark.x, mark.y + 0.2, mark.z, 8, wide / 2, 0.1, wide / 2, 0.01);
		level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.6f, 0.5f);
		if (owner != null && owner.isAlive()) for (LivingEntity e : Combat.around(owner, new AABB(mark, mark).inflate(wide, 3, wide))) {
			if (e.position().subtract(mark).horizontalDistance() > wide) continue;
			if (e.hurtServer(level, damageSources().mobAttack(owner), ThanosRules.ROCK)) Combat.knock(e, e.position().subtract(mark), 0.35, 0.3);
		}
		discard();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
