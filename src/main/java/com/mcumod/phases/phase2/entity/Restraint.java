package com.mcumod.phases.phase2.entity;

import com.mcumod.core.combat.Combat;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Something that keeps one living thing where it is: the cage Veronica drops around it, or the pincers the nanites of
 * the Mark 50 close on its feet. Never saved: whoever comes back to the world comes back free.
 */
public class Restraint extends Entity {

	private static final EntityDataAccessor<Boolean> CAGE = SynchedEntityData.defineId(Restraint.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(Restraint.class, EntityDataSerializers.FLOAT);

	/** Ticks the cage takes to come down, and from how high. */
	public static final int FALL = 12;
	private static final double HEIGHT = 26;
	/** Ticks someone who got out cannot be caught again. */
	private static final int RESPITE = 100;
	/** From this much health on, one is not held for long. */
	private static final float MIGHTY = 150;
	private static final Map<LivingEntity, Long> FREED = new WeakHashMap<>();

	private LivingEntity held;
	private Vec3 place = Vec3.ZERO;
	private int left;
	private float strength;

	public Restraint(EntityType<? extends Restraint> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** False when nothing can be closed on it: too big, held already, or free for too short a time. */
	public static boolean canHold(LivingEntity target) {
		return target.isAlive() && target.getBbWidth() <= 4 && target.getBbHeight() <= 7 && !target.isPassenger()
				&& FREED.getOrDefault(target, Long.MIN_VALUE) <= target.level().getGameTime();
	}

	/** Closes on that one. Bosses tear it open three times sooner, players have half the time of a beast. */
	public static void hold(ServerLevel level, LivingEntity target, boolean cage, int ticks) {
		Restraint it = new Restraint(Phase2Entities.RESTRAINT, level);
		it.held = target;
		it.place = target.position();
		it.left = (target.getMaxHealth() >= MIGHTY ? ticks / 3 : target instanceof Player ? ticks / 2 : ticks) + (cage ? FALL : 0);
		it.strength = cage ? 60 : Float.MAX_VALUE;
		it.entityData.set(CAGE, cage);
		it.entityData.set(SIZE, cage ? Math.max(1f, Math.max(target.getBbWidth() / 1.5f, target.getBbHeight() / 2.5f)) : Math.max(0.7f, target.getBbWidth() / 0.7f));
		it.snapTo(cage ? it.place.add(0, HEIGHT, 0) : it.place, 0f, 0f);
		it.refreshDimensions();
		FREED.put(target, level.getGameTime() + it.left + RESPITE);
		level.addFreshEntity(it);
	}

	public boolean isCage() {
		return entityData.get(CAGE);
	}

	public float size() {
		return entityData.get(SIZE);
	}

	/** Down, and shut. */
	public boolean isShut() {
		return !isCage() || tickCount >= FALL;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(CAGE, false);
		builder.define(SIZE, 1f);
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return isCage() ? EntityDimensions.scalable(2.4f * size(), 3f * size()) : EntityDimensions.scalable(size(), 0.4f);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);
		if (CAGE.equals(data) || SIZE.equals(data)) refreshDimensions();
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (held == null || !held.isAlive() || held.isRemoved() || held.level() != level || --left <= 0 || strength <= 0) {
			open(level);
			return;
		}
		if (!isShut()) {
			// It follows whoever it falls on; running away in time is still possible, being quick enough.
			if (tickCount < FALL / 2) place = held.position();
			double done = tickCount / (double) FALL;
			setPos(place.add(0, HEIGHT * (1 - done * done), 0));
			return;
		}
		if (isCage() && tickCount == FALL) {
			setPos(place);
			level.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1f, 0.5f);
			level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 40, size(), 0.05, size(), 0.08);
			if (held.position().distanceTo(place) > 1.2 * size()) { // it was quick enough
				FREED.remove(held);
				held = null;
				return;
			}
		}
		keep(level);
	}

	private void keep(ServerLevel level) {
		double room = isCage() ? 0.45 * size() : 0.15;
		Vec3 off = held.position().subtract(place);
		if (isCage() || held.onGround()) held.resetFallDistance();
		else if (off.y < 0) place = held.position(); // caught in the air: it falls with them
		if (off.multiply(1, 0, 1).length() > room || off.y > 0.6) held.teleportTo(place.x, Math.min(held.getY(), place.y + 0.1), place.z);
		held.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 9, false, false, false));
		if (!(held instanceof Player)) held.setDeltaMovement(0, Math.min(0, held.getDeltaMovement().y), 0);
		if (held instanceof Mob mob) mob.getNavigation().stop();
		setPos(place);
		// Whoever is in there hits the bars.
		if (isCage() && held instanceof Mob && tickCount % 20 == 0) {
			strength -= held.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? (float) held.getAttributeValue(Attributes.ATTACK_DAMAGE) : 1;
			rattle(level);
		}
	}

	private void rattle(ServerLevel level) {
		level.playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_HURT, SoundSource.PLAYERS, 0.6f, 0.7f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + size(), getZ(), 8, 0.7 * size(), 0.6 * size(), 0.7 * size(), 0.05);
	}

	private void open(ServerLevel level) {
		level.playSound(null, blockPosition(), isCage() ? SoundEvents.IRON_GOLEM_DAMAGE : SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1f, 0.8f);
		level.sendParticles(isCage() ? ParticleTypes.LAVA : ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.5, getZ(), 24, 0.6 * size(), 0.6 * size(), 0.6 * size(), 0.1);
		discard();
	}

	/** Only a player who is inside meets the bars: the others strike between them. */
	@Override
	public boolean isPickable() {
		return isCage() && isShut() && level().players().stream().anyMatch(p -> !p.isSpectator() && getBoundingBox().contains(p.getEyePosition()));
	}

	@Override
	public boolean canBeHitByProjectile() {
		return false;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (!isCage() || !isShut() || source.getEntity() != held || held == null) return false;
		strength -= amount;
		rattle(level);
		return true;
	}

	/** Whoever holds a cage up in their sights: large enough, near enough, in the open. */
	public static LivingEntity aimed(LivingEntity by, double range) {
		return Combat.alongBeam(by, Combat.lookEnd(by, range), 0.7).stream().filter(Restraint::canHold).findFirst().orElse(null);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
