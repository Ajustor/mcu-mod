package com.mcumod.phases.phase3.bifrost;

import com.mcumod.phases.phase3.entity.Phase3Entities;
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

/** Where the Bifrost touches a world: the column, then the runes it burnt there. Only light, no block changes. */
public class BifrostColumn extends Entity {

	private static final EntityDataAccessor<Long> BORN = SynchedEntityData.defineId(BifrostColumn.class, EntityDataSerializers.LONG);

	public BifrostColumn(EntityType<? extends BifrostColumn> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static BifrostColumn strike(ServerLevel level, Vec3 at) {
		BifrostColumn column = new BifrostColumn(Phase3Entities.BIFROST, level);
		column.entityData.set(BORN, level.getGameTime());
		column.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0f);
		level.addFreshEntity(column);
		return column;
	}

	/** In ticks, the same for whoever comes later. */
	public float age(float partial) {
		return level().getGameTime() - entityData.get(BORN) + partial;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(BORN, 0L);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && age(0) > BifrostSequence.BURNT) discard();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 256 * 256;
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
