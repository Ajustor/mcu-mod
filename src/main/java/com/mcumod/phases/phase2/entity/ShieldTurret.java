package com.mcumod.phases.phase2.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.phase2.ability.AgentAbilities;
import com.mcumod.phases.phase2.ability.AgentTactics;
import com.mcumod.phases.story.entity.EnergyBolt;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The turret an agent sets down: it shoots at monsters on its own for twenty seconds, the marked one first. One each, never saved, nothing to pick up. */
public class ShieldTurret extends Entity {

	private static final int LIFE = 400, EVERY = 12, UNFOLDS = 10;
	private static final double SIGHT = 16, MUZZLE = 0.78;
	private UUID owner;

	public ShieldTurret(EntityType<? extends ShieldTurret> type, Level level) {
		super(type, level);
	}

	public static boolean has(ServerLevel level, Player owner) {
		return !level.getEntities(Phase2Entities.SHIELD_TURRET, t -> owner.getUUID().equals(t.owner)).isEmpty();
	}

	/** In front of its owner, or where they stand when there is no room. The one they had goes. */
	public static boolean set(ServerLevel level, Player owner) {
		return set(level, owner, owner);
	}

	/** @param by whoever sets it down for them */
	public static boolean set(ServerLevel level, Player owner, LivingEntity by) {
		for (ShieldTurret old : level.getEntities(Phase2Entities.SHIELD_TURRET, t -> owner.getUUID().equals(t.owner))) old.leave(level);
		ShieldTurret one = new ShieldTurret(Phase2Entities.SHIELD_TURRET, level);
		one.owner = owner.getUUID();
		Vec3 at = by.position().add(Vec3.directionFromRotation(0, by.getYRot()).scale(1.6)).add(0, 0.1, 0);
		one.snapTo(at.x, at.y, at.z, by.getYRot(), 0);
		if (!level.noCollision(one)) one.snapTo(by.getX(), by.getY(), by.getZ(), by.getYRot(), 0);
		return level.addFreshEntity(one);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount > LIFE || !(level.getEntity(owner) instanceof Player by) || !by.isAlive() || by.distanceTo(this) > 64) {
			leave(level);
			return;
		}
		setDeltaMovement(0, onGround() ? -0.05 : Math.max(-1, getDeltaMovement().y - 0.08), 0);
		move(MoverType.SELF, getDeltaMovement());
		if (tickCount < UNFOLDS || tickCount % EVERY != 0) return;
		Vec3 muzzle = position().add(0, MUZZLE, 0);
		LivingEntity target = Combat.inRadius(by, position(), SIGHT).stream().filter(e -> e instanceof Enemy && sees(level, muzzle, e))
				.min(Comparator.comparing((LivingEntity e) -> !AgentTactics.isMarked(e, by)).thenComparingDouble(e -> e.distanceToSqr(this))).orElse(null);
		if (target == null) return;
		Vec3 at = target.getBoundingBox().getCenter(), way = at.subtract(muzzle).normalize();
		setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
		EnergyBolt.fire(level, by, muzzle.add(way.scale(0.6)), at, 2, HeroPowers.damage(by, AgentAbilities.PATH, 3f), 0, EnergyBolt.SHIELD).volley(0.5f);
		level.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.5f, 1.8f);
	}

	private boolean sees(ServerLevel level, Vec3 from, LivingEntity target) {
		return level.clip(new ClipContext(from, target.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** The one that player has out, if any. */
	public static void pack(ServerPlayer player) {
		for (ShieldTurret one : player.level().getEntities(Phase2Entities.SHIELD_TURRET, t -> player.getUUID().equals(t.owner))) one.leave(player.level());
	}

	private void leave(ServerLevel level) {
		level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 8, 0.2, 0.3, 0.2, 0.01);
		discard();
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
