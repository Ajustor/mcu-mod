package com.mcumod.phases.phase2.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.energy.EnergyShot;
import com.mcumod.core.entity.ReturningWeapon;
import com.mcumod.phases.phase1.entity.MicroMissile;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** A small portal hung in the air: the shots of enemies that enter it come out towards whoever shot them. One each, never saved. */
public class ReturnPortal extends Entity {

	public static final int LIFE = 160;
	public static final double RADIUS = 1.3;
	private UUID owner;

	public ReturnPortal(EntityType<? extends ReturnPortal> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Ahead of its owner, across the way they look. The one they had goes. */
	public static boolean open(ServerLevel level, Player owner) {
		for (ReturnPortal old : level.getEntities(Phase2Entities.RETURN_PORTAL, p -> owner.getUUID().equals(p.owner))) old.discard();
		ReturnPortal one = new ReturnPortal(Phase2Entities.RETURN_PORTAL, level);
		one.owner = owner.getUUID();
		Vec3 at = owner.position().add(Vec3.directionFromRotation(0, owner.getYRot()).scale(2));
		one.snapTo(at.x, at.y, at.z, owner.getYRot(), 0);
		return level.addFreshEntity(one);
	}

	private Vec3 middle() {
		return position().add(0, RADIUS, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount > LIFE || !(level.getEntity(owner) instanceof Player by) || !by.isAlive()) {
			level.playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5f, 1.6f);
			discard();
			return;
		}
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(3))) {
			// Those that go back to a hand carry an item: it stays theirs.
			if (shot instanceof ReturningWeapon || shot instanceof ThrownTrident) continue;
			Entity from = shot.getOwner();
			if (from == by || from != null && Combat.isFriend(by, from)) continue;
			Vec3 at = shot.position();
			if (enters(new Vec3(shot.xo, shot.yo, shot.zo), at) || enters(at, at.add(shot.getDeltaMovement()))) giveBack(level, shot, from, by);
		}
	}

	/** Whether the way from one to the other goes through the ring. */
	private boolean enters(Vec3 from, Vec3 to) {
		Vec3 ahead = Vec3.directionFromRotation(0, getYRot()), middle = middle();
		double a = from.subtract(middle).dot(ahead), b = to.subtract(middle).dot(ahead);
		return a > 0 != b > 0 && from.lerp(to, a / (a - b)).distanceTo(middle) < RADIUS;
	}

	private void giveBack(ServerLevel level, Projectile shot, Entity from, Player by) {
		Vec3 way = from == null ? shot.getDeltaMovement().scale(-1) : from.getBoundingBox().getCenter().subtract(middle());
		double speed = Math.max(1, shot.getDeltaMovement().length());
		if (shot instanceof MicroMissile missile) missile.loseTarget(by);
		if (shot instanceof EnergyShot energy) energy.volley(0.5f);
		shot.setOwner(by);
		Vec3 out = middle().add(way.normalize().scale(0.4));
		shot.setPos(out.x, out.y, out.z);
		shot.setDeltaMovement(way.normalize().scale(speed));
		shot.needsSync = true;
		level.sendParticles(ParticleTypes.WAX_ON, out.x, out.y, out.z, 14, 0.3, 0.3, 0.3, 0.2);
		level.playSound(null, blockPosition(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 1f, 1.5f);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
