package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.core.McuSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The long ship Malekith comes in. It is over the field from the very first moment: only its picture comes out of the ash, and goes back into it. It is never
 * saved, and touches nothing.
 */
public class DarkCruiser extends Entity {

	private static final EntityDataAccessor<Long> THERE = SynchedEntityData.defineId(DarkCruiser.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> LEAVES = SynchedEntityData.defineId(DarkCruiser.class, EntityDataSerializers.LONG);
	/** Game time from which it lights what is under it, less than nothing while it does not. */
	private static final EntityDataAccessor<Long> LIT = SynchedEntityData.defineId(DarkCruiser.class, EntityDataSerializers.LONG);
	private static final long NEVER = Long.MAX_VALUE;

	public DarkCruiser(EntityType<? extends DarkCruiser> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static DarkCruiser come(ServerLevel level) {
		DarkCruiser one = new DarkCruiser(SvartalfEntities.DARK_CRUISER, level);
		one.entityData.set(THERE, level.getGameTime() + MalekithRules.FLIES);
		Vec3 at = Vec3.atBottomCenterOf(Svartalfheim.FIELD).add(0, MalekithRules.HOVERS, 0);
		one.snapTo(at.x, at.y, at.z, 0, 0);
		level.addFreshEntity(one);
		one.hum(level);
		return one;
	}

	/** Far away as it is, everybody around has to hear it. */
	private void hum(ServerLevel level) {
		for (ServerPlayer player : level.players()) if (player.distanceTo(this) < 160) {
			Vec3 way = position().subtract(player.position()).normalize().scale(10);
			level.playSound(null, player.getX() + way.x, player.getY() + way.y, player.getZ() + way.z, McuSounds.DARK_SHIP, SoundSource.HOSTILE, 1.6f, 1f);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(THERE, 0L);
		builder.define(LEAVES, NEVER);
		builder.define(LIT, -1L);
	}

	void light(boolean on) {
		if (on == entityData.get(LIT) >= 0) return;
		entityData.set(LIT, on ? level().getGameTime() : -1L);
	}

	void leave() {
		if (isLeaving() || !(level() instanceof ServerLevel level)) return;
		light(false);
		// Not before it is there: its picture would jump.
		entityData.set(LEAVES, Math.max(level.getGameTime(), entityData.get(THERE)) + 10);
		hum(level);
	}

	boolean isLeaving() {
		return entityData.get(LEAVES) != NEVER;
	}

	/** Over the field, neither coming nor going. */
	boolean isThere() {
		return !isLeaving() && level().getGameTime() >= entityData.get(THERE);
	}

	/** Where its picture is from here, and which way it is turned: see {@link MalekithRules#coming}. */
	public double[] way(double now) {
		return now > entityData.get(LEAVES) ? MalekithRules.going(now - entityData.get(LEAVES)) : MalekithRules.coming(entityData.get(THERE) - now);
	}

	/** How much of its light is on, from 0 to 1. */
	public float shines(double now) {
		long since = entityData.get(LIT);
		return since < 0 ? 0 : (float) Math.clamp((now - since) / 12, 0, 1);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (level.getGameTime() - entityData.get(LEAVES) > MalekithRules.GOES || tickCount % 20 == 2 && !AetherWatch.owns(level, this)) discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
