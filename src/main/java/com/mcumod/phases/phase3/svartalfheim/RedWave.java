package com.mcumod.phases.phase3.svartalfheim;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What one sees of a red wave along the ground, as high as one has to jump. Whom it touches, {@link Malekith} says. Never saved. */
public class RedWave extends Entity {

	/** Game time it left him: everybody sees it where it is, however late they were told of it. */
	private static final EntityDataAccessor<Long> LEFT = SynchedEntityData.defineId(RedWave.class, EntityDataSerializers.LONG);

	public RedWave(EntityType<? extends RedWave> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static void roll(ServerLevel level, Vec3 from) {
		RedWave one = new RedWave(SvartalfEntities.RED_WAVE, level);
		one.entityData.set(LEFT, level.getGameTime());
		one.snapTo(from.x, from.y, from.z, 0, 0);
		level.addFreshEntity(one);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(LEFT, 0L);
	}

	/** How far from its middle it is, less than nothing once it is over. */
	public double far(double now) {
		return MalekithRules.wave(now - entityData.get(LEFT));
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && far(level().getGameTime()) < 0) discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96 * 96;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
