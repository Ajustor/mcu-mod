package com.mcumod.phases.phase3.entity;

import com.mcumod.phases.phase3.ability.SpiderAbilities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The little spider that leaves the emblem of the suit and hovers where it was sent. What it sees around it shows on the
 * screen of whoever sent it, and of nobody else. Any blow brings it down; it carries nothing and is never saved.
 */
public class ScoutDrone extends Entity {

	public static final int LIFETIME = 700;
	public static final double SIGHT = 20;
	private static final double SPEED = 0.7;
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ScoutDrone.class, EntityDataSerializers.INT);

	private Vec3 post;
	private boolean home;

	public ScoutDrone(EntityType<? extends ScoutDrone> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public ScoutDrone(ServerLevel level, Player owner, Vec3 post) {
		this(Phase3Entities.SCOUT_DRONE, level);
		entityData.set(OWNER, owner.getId());
		this.post = post;
		Vec3 from = owner.getEyePosition().add(owner.getLookAngle().scale(0.5)).add(0, -0.4, 0);
		snapTo(from.x, from.y, from.z, owner.getYRot(), 0f);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, 0);
	}

	/** Null once they are gone, or in another world. */
	public Player owner() {
		return level().getEntity(entityData.get(OWNER)) instanceof Player player ? player : null;
	}

	/** Its owner wants it back. */
	public void recall() {
		home = true;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) return;
		Player owner = owner();
		if (owner == null || !owner.isAlive() || post == null || !SpiderAbilities.suited(owner)) {
			leave();
			return;
		}
		if (tickCount > LIFETIME) home = true;
		Vec3 goal = home ? owner.getEyePosition().add(0, -0.4, 0) : post;
		Vec3 way = goal.subtract(position());
		if (home && (way.length() < 0.8 || tickCount > LIFETIME + 100 || way.length() > 64)) {
			leave();
			return;
		}
		if (home) noPhysics = true; // the shortest way
		Vec3 speed = way.length() > SPEED ? way.normalize().scale(SPEED) : way.scale(0.4);
		setDeltaMovement(getDeltaMovement().lerp(speed, 0.4));
		move(MoverType.SELF, getDeltaMovement());
		// Looks where it goes, then all around.
		if (way.length() > 1) setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		else setYRot(getYRot() + 3f);
	}

	private void leave() {
		if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0.01);
		discard();
	}

	@Override
	public boolean isPickable() {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (isRemoved() || source.getEntity() == owner() && source.getEntity() != null) return false;
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 14, 0.15, 0.1, 0.15, 0.3);
		playSound(SoundEvents.ITEM_BREAK.value(), 0.8f, 1.6f);
		discard();
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
