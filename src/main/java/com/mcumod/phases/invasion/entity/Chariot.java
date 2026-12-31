package com.mcumod.phases.invasion.entity;

import com.mcumod.phases.story.entity.EnergyBolt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A flying chariot, its pilot in front and its gunner behind: one thing, that falls as one. It comes from afar, warns, fires all along its run, and turns round. */
public class Chariot extends Flyer {

	private static final int WARNS = 18, BURST = 5, BETWEEN = 4, SEES = 40;
	private static final double SPEED = 0.85, TURN = 0.075;

	/** Whether it comes at somebody, or gets further away to come back. */
	private boolean run;
	private int clock;
	private Vec3 start;
	/** Client: how far it leans in its turns, in degrees. */
	private float lean, leaned;

	public Chariot(EntityType<? extends Chariot> type, Level level) {
		super(type, level);
		this.xpReward = 14;
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 36).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 72).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	/** Out of the hole, nose down. */
	public void emerge() {
		home(BlockPos.containing(getX(), ground(position()), getZ()));
		way = new Vec3(0, -SPEED, 0);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		clock++;
		LivingEntity target = getTarget();
		if (target == null || !target.isAlive()) {
			act(NONE);
			run = false;
			start = null;
			double angle = tickCount * 0.02 + getId();
			flyTo(home().add(Math.cos(angle) * 26, 18, Math.sin(angle) * 26), SPEED * 0.7, TURN, 5);
			return;
		}
		double away = target.position().subtract(position()).horizontalDistance();
		if (!run) {
			if (start == null) {
				double angle = random.nextDouble() * Math.PI * 2;
				start = target.position().add(Math.cos(angle) * 38, 15, Math.sin(angle) * 38);
				clock = 0;
			}
			flyTo(start, SPEED, TURN, 5);
			if (clock < 140 && start.subtract(position()).horizontalDistance() > 7) return;
			run = true;
			start = null;
			clock = 0;
			return;
		}
		// Low enough over them to be reached with a sword and a good jump.
		flyTo(target.position().add(0, away > 14 ? 9 : 4.2, 0), SPEED, TURN, 2.6);
		Vec3 to = target.position().subtract(position());
		switch (action()) {
			case NONE -> {
				if (away < 32 && away > 14 && way.normalize().dot(to.normalize()) > 0.75 && getSensing().hasLineOfSight(target)) {
					act(WARN);
					playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.6f, 1.7f);
				}
			}
			case WARN -> {
				if (actionTime() >= WARNS) act(STRIKE);
			}
			default -> {
				if (actionTime() % BETWEEN == 0) fire(level, target);
				if (actionTime() >= BURST * BETWEEN) act(NONE);
			}
		}
		if (clock > 160 || away < 5) {
			act(NONE);
			run = false;
		}
	}

	/** Low over the streets, it meets towers: it sees them from far enough to be above them in time. */
	@Override
	protected Vec3 step(Vec3 way, double speed, double clear) {
		return Flight.over(this::ground, position(), way, clear, climb(speed), SEES);
	}

	private void fire(ServerLevel level, LivingEntity target) {
		Vec3 side = new Vec3(-way.z, 0, way.x).normalize().scale(actionTime() / BETWEEN % 2 == 0 ? 0.8 : -0.8);
		Vec3 from = position().add(way.normalize().scale(2)).add(side).add(0, 0.5, 0);
		// Walks up to where they are: whoever keeps moving is missed.
		Vec3 at = target.getBoundingBox().getCenter().add((random.nextDouble() - 0.5) * 1.6, (random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.5) * 1.6);
		EnergyBolt.fire(level, this, from, at, 1.9, 4, 0, Chitauri.LIGHT);
		level.playSound(null, blockPosition(), SoundEvents.SHULKER_SHOOT, getSoundSource(), 1.4f, 1.1f);
	}

	@Override
	public void tick() {
		float before = getYRot();
		super.tick();
		if (!level().isClientSide()) return;
		leaned = lean;
		float turned = net.minecraft.util.Mth.wrapDegrees(getYRot() - before);
		lean += (Math.clamp(turned * 9f, -50f, 50f) - lean) * 0.2f;
		if (tickCount % 2 == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.4, getZ(), 0, 0, 0);
		if (isDeadOrDying()) for (int i = 0; i < 3; i++) level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 0, 0.05, 0);
	}

	public float lean(float partialTick) {
		return leaned + (lean - leaned) * partialTick;
	}

	/** Goes down in a spin, and bursts where it falls. No block is the worse for it. */
	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel level)) return;
		if (way.lengthSqr() < 0.01) way = getLookAngle().scale(0.4);
		way = new Vec3(way.x * 0.97, Math.max(-1.4, way.y - 0.06), way.z * 0.97);
		setPos(position().add(way));
		setYRot(getYRot() + 17);
		yBodyRot = yHeadRot = getYRot();
		if (getY() > ground(position()) + 0.6 && deathTime < 80) return;
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
		playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 1.1f);
		remove(RemovalReason.KILLED);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ELYTRA_FLYING;
	}

	@Override
	protected float getSoundVolume() {
		return 0.5f;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}
}
