package com.mcumod.phases.outriders.entity;

import com.mcumod.phases.outriders.Assaults;
import com.mcumod.phases.outriders.OutriderRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A needle as high as a tower. It stands where it lands from the very first moment: only its picture falls, and later leaves. The ground
 * is as it was before. It is never saved: what goes on puts it back.
 */
public class NeedleShip extends Entity {

	/** How much taller than drawn. */
	public static final float SCALE = 16;
	private static final EntityDataAccessor<Long> LANDS = SynchedEntityData.defineId(NeedleShip.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> LEAVES = SynchedEntityData.defineId(NeedleShip.class, EntityDataSerializers.LONG);
	private static final long NEVER = Long.MAX_VALUE;
	private boolean landed;

	public NeedleShip(EntityType<? extends NeedleShip> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** @param lands game time at which it touches the ground, in the past for one that stands there */
	public static NeedleShip fall(ServerLevel level, BlockPos at, long lands) {
		NeedleShip one = new NeedleShip(OutriderEntities.SHIP, level);
		one.entityData.set(LANDS, lands);
		one.landed = lands <= level.getGameTime();
		one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (at.getX() * 31 + at.getZ() * 17) % 360, 0);
		level.addFreshEntity(one);
		return one;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(LANDS, 0L);
		builder.define(LEAVES, NEVER);
	}

	public void leave() {
		if (entityData.get(LEAVES) != NEVER || !(level() instanceof ServerLevel level)) return;
		entityData.set(LEAVES, level.getGameTime() + 20 + getRandom().nextInt(30));
		playSound(SoundEvents.BEACON_ACTIVATE, 4f, 0.5f);
	}

	/** How high above the ground its picture is, in blocks. */
	public double above(double now) {
		if (now > entityData.get(LEAVES)) return 0.022 * Math.pow(now - entityData.get(LEAVES), 2);
		return OutriderRules.above(entityData.get(LANDS) - now);
	}

	public boolean isDown(double now) {
		return now >= entityData.get(LANDS) && now <= entityData.get(LEAVES);
	}

	/** Ticks since it touched the ground, less than 0 before. */
	public double landed(double now) {
		return now - entityData.get(LANDS);
	}

	@Override
	public void tick() {
		super.tick();
		long now = level().getGameTime();
		if (!(level() instanceof ServerLevel level)) {
			trail(now);
			return;
		}
		if (!landed && isDown(now)) {
			landed = true;
			land(level);
		}
		if (now - entityData.get(LEAVES) > 110 || tickCount % 20 == 1 && !Assaults.owns(level, this)) discard();
	}

	private void land(ServerLevel level) {
		BlockState under = level.getBlockState(blockPosition().below());
		if (!under.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), getX(), getY() + 0.5, getZ(), 160, 5, 1, 5, 0.4);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, getX(), getY() + 1, getZ(), 2, 2, 0, 2, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true, getX(), getY() + 1, getZ(), 50, 6, 1, 6, 0.03);
		// Far away as it is, everybody around has to feel it.
		for (ServerPlayer player : level.players()) if (player.distanceTo(this) < 220) {
			var from = position().subtract(player.position()).normalize().scale(Math.min(18, player.distanceTo(this)));
			player.level().playSound(null, player.getX() + from.x, player.getY() + from.y, player.getZ() + from.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6f, 0.45f);
		}
	}

	/** Fire while it falls, embers at its foot once it stands. */
	private void trail(long now) {
		double up = getY() + above(now);
		if (!isDown(now)) {
			for (int i = 0; i < 6; i++) {
				double x = getX() + getRandom().nextGaussian() * 2, z = getZ() + getRandom().nextGaussian() * 2;
				level().addAlwaysVisibleParticle(i < 2 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.FLAME, true, x, up + (now > entityData.get(LEAVES) ? 0 : 20 + getRandom().nextDouble() * 34), z, 0, now > entityData.get(LEAVES) ? -0.2 : 0.3, 0);
			}
		} else if (getRandom().nextInt(3) == 0) level().addParticle(ParticleTypes.LAVA, getX() + getRandom().nextGaussian() * 2.5, getY() + 0.4, getZ() + getRandom().nextGaussian() * 2.5, 0, 0, 0);
	}

	@Override
	public boolean canBeCollidedWith(Entity other) {
		return isDown(level().getGameTime());
	}

	@Override
	public boolean isPickable() {
		return isDown(level().getGameTime());
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getDirectEntity() != null) level.playSound(null, source.getDirectEntity().blockPosition(), SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.HOSTILE, 1f, 0.6f);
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
