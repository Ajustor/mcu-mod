package com.mcumod.core.energy;

import com.mcumod.core.combat.Combat;
import java.util.function.BiConsumer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A shot of energy: seen coming, stopped by any shield and by the domes ({@link EnergyDomes}). Harms no block. */
public class EnergyShot extends ThrowableProjectile {

	/** The way made during this tick, for the client to draw. */
	public static BiConsumer<EnergyShot, Vec3> trail = (bolt, from) -> { };
	/** Whose weapons do not answer for now: what they shoot never leaves. */
	public static java.util.function.Predicate<LivingEntity> silenced = one -> false;
	private static final int LIFE = 50;
	private static final int PALE = 0x9FD8FF;
	private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(EnergyShot.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> BLAST = SynchedEntityData.defineId(EnergyShot.class, EntityDataSerializers.FLOAT);

	private float damage = 4;
	private float players = 1;
	private boolean volley;

	public EnergyShot(EntityType<? extends EnergyShot> type, Level level) {
		super(type, level);
	}

	/**
	 * What is shot.
	 *
	 * @param speed blocks each tick
	 * @param blast how far it hurts around where it lands, 0 for a plain shot
	 */
	public record Charge(double speed, float damage, float blast, int colour) {
	}

	public static EnergyShot fire(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, Charge charge) {
		return new EnergyShot(EnergyModule.SHOT, level).let(level, owner, from, at, charge.speed(), charge.damage(), charge.blast(), charge.colour());
	}

	protected EnergyShot let(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, double speed, float damage, float blast, int colour) {
		setOwner(owner);
		setPos(from.x, from.y, from.z);
		setDeltaMovement(at.subtract(from).normalize().scale(speed));
		this.damage = damage;
		entityData.set(COLOUR, colour);
		entityData.set(BLAST, blast);
		if (!silenced.test(owner)) level.addFreshEntity(this);
		return this;
	}

	/**
	 * One of several fired together: it hurts whoever has just been hurt by another one.
	 *
	 * @param players share of the damage left against a player
	 */
	public EnergyShot volley(float players) {
		volley = true;
		this.players = players;
		return this;
	}

	public boolean isVolley() {
		return volley;
	}

	private boolean hurt(ServerLevel level, Entity target) {
		if (volley && target instanceof LivingEntity living) living.damageCooldownTime = 0;
		return target.hurtServer(level, damageSources().thrown(this, getOwner()), target instanceof Player ? damage * players : damage);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(COLOUR, PALE);
		builder.define(BLAST, 0f);
	}

	public int colour() {
		return entityData.get(COLOUR);
	}

	public float blast() {
		return entityData.get(BLAST);
	}

	@Override
	protected double getDefaultGravity() {
		return 0;
	}

	@Override
	protected float getAirDrag() {
		return 1f;
	}

	@Override
	public void tick() {
		Vec3 from = position();
		if (!level().isClientSide()) {
			// The margin of a thrown thing grows every tick: one that stopped at the edge of somebody starts inside of them, and would go through.
			AABB here = getBoundingBox().inflate(1);
			float margin = ProjectileUtil.computeMargin(this);
			for (Entity e : level().getEntities(this, here, this::canHitEntity)) {
				if (!e.getBoundingBox().inflate(margin).contains(from)) continue;
				hitTargetOrDeflectSelf(new EntityHitResult(e, from));
				if (isRemoved()) return;
				break;
			}
		}
		super.tick();
		if (level().isClientSide()) trail.accept(this, from);
		else if (tickCount > LIFE) discard();
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		return super.canHitEntity(entity) && Combat.canHit(getOwner(), entity);
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (level() instanceof ServerLevel level && blast() <= 0) hurt(level, hit.getEntity());
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!(level() instanceof ServerLevel level)) return;
		Vec3 at = hit.getLocation();
		if (blast() > 0) {
			if (getOwner() instanceof LivingEntity owner) {
				for (LivingEntity e : Combat.inRadius(owner, at, blast())) {
					// Those hit from behind a wall are not hit.
					if (!level.clip(new net.minecraft.world.level.ClipContext(at.subtract(getDeltaMovement().normalize().scale(0.3)), e.getBoundingBox().getCenter(),
							net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType().equals(HitResult.Type.MISS)) continue;
					if (hurt(level, e)) Combat.knock(e, e.position().subtract(at), 0.5, 0.25);
				}
			}
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 0.6f, 1.7f);
		}
		level.sendParticles(new DustParticleOptions(colour(), 1.1f), at.x, at.y, at.z, blast() > 0 ? 40 : 9, 0.1 + blast() / 3, 0.1 + blast() / 3, 0.1 + blast() / 3, 0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, getSoundSource(), 0.7f, 1.6f);
		discard();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}
}
