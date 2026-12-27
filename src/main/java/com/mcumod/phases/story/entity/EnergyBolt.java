package com.mcumod.phases.story.entity;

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
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A bolt of the energy HYDRA draws from the Tesseract, or a shot of S.H.I.E.L.D. Seen coming, and stopped by a shield. Harms no block. */
public class EnergyBolt extends ThrowableProjectile {

	public static final int TESSERACT = 0x57B8FF, SHIELD = 0xFFD27A;
	/** The way made during this tick, for the client to draw. */
	public static BiConsumer<EnergyBolt, Vec3> trail = (bolt, from) -> { };
	private static final int LIFE = 50;
	private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(EnergyBolt.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> BLAST = SynchedEntityData.defineId(EnergyBolt.class, EntityDataSerializers.FLOAT);

	private float damage = 4;

	public EnergyBolt(EntityType<? extends EnergyBolt> type, Level level) {
		super(type, level);
	}

	/** @param blast how far it hurts around where it lands, 0 for a plain shot */
	public static EnergyBolt fire(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, double speed, float damage, float blast, int colour) {
		return new EnergyBolt(StoryEntities.ENERGY_BOLT, level).let(level, owner, from, at, speed, damage, blast, colour);
	}

	protected EnergyBolt let(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, double speed, float damage, float blast, int colour) {
		setOwner(owner);
		setPos(from.x, from.y, from.z);
		setDeltaMovement(at.subtract(from).normalize().scale(speed));
		this.damage = damage;
		entityData.set(COLOUR, colour);
		entityData.set(BLAST, blast);
		level.addFreshEntity(this);
		return this;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(COLOUR, TESSERACT);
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
		if (level() instanceof ServerLevel level && blast() <= 0) hit.getEntity().hurtServer(level, damageSources().thrown(this, getOwner()), damage);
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
					if (e.hurtServer(level, damageSources().thrown(this, owner), damage)) Combat.knock(e, e.position().subtract(at), 0.5, 0.25);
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
