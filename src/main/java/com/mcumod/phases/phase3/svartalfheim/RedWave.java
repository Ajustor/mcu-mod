package com.mcumod.phases.phase3.svartalfheim;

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

	public RedWave(EntityType<? extends RedWave> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static void roll(ServerLevel level, Vec3 from) {
		RedWave one = new RedWave(SvartalfEntities.RED_WAVE, level);
		one.snapTo(from.x, from.y, from.z, 0, 0);
		level.addFreshEntity(one);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && MalekithRules.wave(tickCount) < 0) discard();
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
