package com.mcumod.phases.multiverse;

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

/** The tear itself, high above the way it opens: only to be seen, and from afar. {@link Rifts} decides of everything. */
public class SkyRift extends Entity {

	/** Ticks of opening and of closing. */
	public static final int OPENS = 40;
	private static final double SEEN = 220;
	private static final EntityDataAccessor<Boolean> CLOSING = SynchedEntityData.defineId(SkyRift.class, EntityDataSerializers.BOOLEAN);

	public SkyRift(EntityType<? extends SkyRift> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	void closing() {
		entityData.set(CLOSING, true);
	}

	public boolean isClosing() {
		return entityData.get(CLOSING);
	}

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel && !Rifts.owns(this)) discard();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < SEEN * SEEN;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(CLOSING, false);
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
