package com.mcumod.phases.phase1.entity;

import com.mcumod.core.combat.Combat;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The wall Captain America raises: it stands there, looking where he looked. What would hurt his friends or himself through
 * it does not, shots end against it, and monsters are pushed off it. Never saved.
 */
public class HoldTheLine extends Entity {

	public static final int LIFE = 120;
	public static final double WIDTH = 5, HEIGHT = 3;
	private UUID owner;

	public HoldTheLine(EntityType<? extends HoldTheLine> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public HoldTheLine(ServerLevel level, Player owner) {
		this(Phase1Entities.HOLD_THE_LINE, level);
		this.owner = owner.getUUID();
		Vec3 ahead = Vec3.directionFromRotation(0, owner.getYRot());
		Vec3 at = owner.position().add(ahead.scale(2));
		snapTo(at.x, at.y, at.z, owner.getYRot(), 0);
	}

	/** The one that player holds, if any. */
	public static void lower(ServerPlayer player) {
		for (HoldTheLine wall : player.level().getEntities(Phase1Entities.HOLD_THE_LINE, w -> player.getUUID().equals(w.owner))) wall.discard();
	}

	/** Whether that harm would have to come through a wall held for its victim. */
	public static boolean stops(LivingEntity victim, DamageSource source) {
		Vec3 from = source.getSourcePosition();
		if (from == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		for (HoldTheLine wall : victim.level().getEntitiesOfClass(HoldTheLine.class, victim.getBoundingBox().inflate(12))) {
			if (!(victim.level() instanceof ServerLevel level) || !(level.getEntity(wall.owner) instanceof Player by)) continue;
			if (victim != by && !Combat.isFriend(by, victim) || source.getEntity() == by) continue;
			Vec3 to = victim.getBoundingBox().getCenter();
			if (wall.between(new Vec3(from.x, Math.max(from.y, wall.getY() + 0.1), from.z), to)) return true;
		}
		return false;
	}

	private Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	/** Whether the way from one to the other goes through the wall. */
	private boolean between(Vec3 from, Vec3 to) {
		Vec3 ahead = ahead();
		double a = from.subtract(position()).dot(ahead), b = to.subtract(position()).dot(ahead);
		if (a > 0 == b > 0) return false;
		return holds(from.lerp(to, a / (a - b)));
	}

	/** A point of its plane, on it rather than beside or above. */
	private boolean holds(Vec3 point) {
		Vec3 off = point.subtract(position()), ahead = ahead();
		return Math.abs(off.x * -ahead.z + off.z * ahead.x) <= WIDTH / 2 + 0.2 && off.y > -0.5 && off.y < HEIGHT + 0.2;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount > LIFE || !(level.getEntity(owner) instanceof Player by) || !by.isAlive()) {
			level.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7f, 1.6f);
			discard();
			return;
		}
		AABB near = AABB.ofSize(position().add(0, HEIGHT / 2, 0), WIDTH + 6, HEIGHT + 2, WIDTH + 6);
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, near)) {
			Entity from = shot.getOwner();
			if (from == by || from != null && Combat.isFriend(by, from)) continue;
			Vec3 at = shot.position(), before = new Vec3(shot.xo, shot.yo, shot.zo);
			if (!between(before, at) && !between(at, at.add(shot.getDeltaMovement()))) continue;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.1, 0.1, 0.1, 0.2);
			level.playSound(null, shot.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.7f, 1.5f);
			shot.discard();
		}
		Vec3 ahead = ahead();
		for (LivingEntity e : Combat.around(by, near)) {
			if (!(e instanceof Enemy) || Combat.isMassive(e)) continue;
			double side = e.position().subtract(position()).dot(ahead);
			if (Math.abs(side) > 0.5 + e.getBbWidth() / 2 || !holds(e.position().add(0, 0.1, 0))) continue;
			Combat.knock(e, ahead.scale(side < 0 ? -1 : 1), 0.35, 0.05);
		}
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
