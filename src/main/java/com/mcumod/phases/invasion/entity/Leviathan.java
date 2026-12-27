package com.mcumod.phases.invasion.entity;

import com.mcumod.McuMod;
import com.mcumod.core.combat.Combat;
import com.mcumod.phases.invasion.Invasions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An armoured serpent that swims in the sky, nearly fifty blocks of it. It goes round the city, letting soldiers go, then dives on
 * somebody, roaring first. This is its head; the body follows the way the head came, and is hit through {@link LeviathanPart}.
 */
public class Leviathan extends Flyer {

	/** From the tip of the nose to that of the tail. */
	public static final double LENGTH = 46;
	/** Where the parts of the body are, behind the head. */
	private static final double[] PARTS = {8, 15, 22, 29, 36};
	private static final int WARNS = 45, DIVES = 110;
	private static final double SWIMS = 0.62, FALLS = 1.1;

	/** Not saved: it starts again by going round. */
	private enum Mode { EMERGE, ROUND, WARN, DIVE, CLIMB }

	private final Flight.Trail trail = new Flight.Trail(LENGTH + 6);
	private final List<LeviathanPart> parts = new ArrayList<>();
	private Mode mode = Mode.ROUND;
	private int clock;
	private Vec3 aim;
	private boolean dropped;
	private long struck = -1;

	public Leviathan(EntityType<? extends Leviathan> type, Level level) {
		super(type, level);
		this.xpReward = 150;
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 260).add(Attributes.ARMOR, 8).add(Attributes.FOLLOW_RANGE, 96).add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	/** Half as much again for every other player. */
	public void toughen(int players) {
		AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
		if (health != null && players > 1) health.addOrReplacePermanentModifier(new AttributeModifier(McuMod.id("together"), 0.5 * (players - 1), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		setHealth(getMaxHealth());
	}

	/** Out of the hole, head first, all of its length still behind. */
	public void emerge(Vec3 hole) {
		home(BlockPos.containing(hole.x, ground(hole), hole.z));
		setPos(hole.x, hole.y + 4, hole.z);
		way = new Vec3(0.02, -SWIMS, 0);
		trail.reset(position(), way);
		mode = Mode.EMERGE;
	}

	/** Along its body, from the eyes of the client: {@code back} blocks behind the tip of the head. */
	public Vec3 body(double back, float partialTick) {
		return trail.at(back + (1 - partialTick) * position().distanceTo(new Vec3(xo, yo, zo)));
	}

	public boolean isStretched() {
		return !trail.isEmpty();
	}

	@Override
	public void tick() {
		super.tick();
		if (isRemoved()) return;
		if (trail.isEmpty()) trail.reset(position(), calculateViewVector(getXRot(), getYRot()));
		trail.push(position());
		if (level() instanceof ServerLevel level && isAlive()) drag(level);
	}

	private void drag(ServerLevel level) {
		if (parts.isEmpty()) for (double back : PARTS) {
			LeviathanPart part = InvasionEntities.LEVIATHAN_PART.create(level, EntitySpawnReason.TRIGGERED);
			if (part == null) return;
			part.of(this);
			Vec3 at = trail.at(back);
			part.snapTo(at.x, at.y, at.z, 0, 0);
			parts.add(part);
			level.addFreshEntity(part);
		}
		for (int i = 0; i < parts.size(); i++) {
			Vec3 at = trail.at(PARTS[i]);
			parts.get(i).setPos(at.x, at.y, at.z);
		}
	}

	// ------------------------------------------------------------------------------------------------ what it does

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		clock++;
		LivingEntity target = getTarget();
		if (target != null && !target.isAlive()) target = null;
		switch (mode) {
			case EMERGE -> {
				flyTo(home().add(0, 30, 0), SWIMS, 0.03, 12);
				if (clock > LENGTH / SWIMS || getY() < home().y + 34) turn(Mode.ROUND);
			}
			case ROUND -> {
				Vec3 centre = target == null ? home() : target.position().lerp(home(), 0.4);
				double angle = Math.atan2(getZ() - centre.z, getX() - centre.x) + 0.5;
				flyTo(new Vec3(centre.x + Math.cos(angle) * 32, Math.max(centre.y, home().y) + 17, centre.z + Math.sin(angle) * 32), SWIMS, 0.035, 7);
				if (clock % 260 == 130 && isEnlisted()) Invasions.drop(level, this, 2);
				if (clock < 200 + getId() % 60 || target == null) return;
				playSound(SoundEvents.ENDER_DRAGON_GROWL, 5f, 0.55f);
				act(WARN);
				turn(Mode.WARN);
			}
			case WARN -> {
				// Towards them, slowly: one sees who it is for.
				if (target != null) aim = target.position();
				if (aim == null) {
					rest();
					return;
				}
				flyTo(aim.add(0, 16, 0), SWIMS * 0.6, 0.07, 7);
				if (clock < WARNS) return;
				act(STRIKE);
				turn(Mode.DIVE);
				playSound(SoundEvents.WARDEN_ROAR, 4f, 0.6f);
			}
			case DIVE -> {
				if (target != null && clock < 14) aim = target.position();
				flyTo(aim.add(0, 1.6, 0), FALLS, 0.09, 1.6);
				ram(level);
				if (!dropped && position().distanceTo(aim) < 14) {
					dropped = true;
					if (isEnlisted()) Invasions.drop(level, this, 2);
				}
				if (clock < DIVES && position().subtract(aim).horizontalDistance() > 3.5) return;
				aim = position().add(way.multiply(1, 0, 1).normalize().scale(40)).add(0, 26, 0);
				turn(Mode.CLIMB);
			}
			case CLIMB -> {
				flyTo(aim, FALLS * 0.85, 0.06, 3);
				// The body still comes after the head.
				if (clock < 40) ram(level);
				if (clock > 60) rest();
			}
		}
	}

	private void turn(Mode mode) {
		this.mode = mode;
		clock = 0;
		dropped = false;
	}

	private void rest() {
		act(NONE);
		aim = null;
		turn(Mode.ROUND);
	}

	/** All of it is heavy. */
	private void ram(ServerLevel level) {
		strike(level, getBoundingBox());
		for (LeviathanPart part : parts) strike(level, part.getBoundingBox());
		if (level.getGameRules().get(Invasions.DAMAGE)) wreck(level);
	}

	private void strike(ServerLevel level, AABB box) {
		for (LivingEntity e : Combat.around(this, box.inflate(0.4))) {
			if (e.hurtServer(level, damageSources().mobAttack(this), 10)) Combat.knock(e, e.position().subtract(box.getCenter()).add(way.scale(3)), 1.5, 0.5);
		}
	}

	/** Leaves, glass and the like, where the rules of the world let it. It never goes lower than just above the roofs: what it skims counts. */
	private void wreck(ServerLevel level) {
		int left = 8;
		for (BlockPos pos : BlockPos.betweenClosed(getBoundingBox().inflate(0.6).expandTowards(0, -2, 0))) {
			BlockState state = level.getBlockState(pos);
			float hard = state.getDestroySpeed(level, pos);
			if (state.isAir() || hard < 0 || hard > 0.4f || state.hasBlockEntity() || !state.getFluidState().isEmpty()) continue;
			level.destroyBlock(pos.immutable(), false, this);
			if (--left == 0) return;
		}
	}

	// ------------------------------------------------------------------------------------------------ hit, and down

	/** Struck somewhere along its body. A blow that touches several parts at once is one blow. */
	boolean hurtPart(ServerLevel level, DamageSource source, float amount, boolean continuous) {
		if (struck == level.getGameTime()) return false;
		struck = level.getGameTime();
		if (continuous) damageCooldownTime = 0;
		return hurtServer(level, source, amount);
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		parts.forEach(LeviathanPart::discard);
		parts.clear();
		super.onRemoval(reason);
	}

	/** Falls from the sky, all along its length, and harms nobody any more. */
	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel level)) return;
		if (deathTime == 1) {
			parts.forEach(LeviathanPart::discard);
			playSound(SoundEvents.ENDER_DRAGON_DEATH, 4f, 0.7f);
			if (way.lengthSqr() < 0.01) way = getLookAngle().scale(SWIMS);
		}
		boolean down = getY() <= ground(position()) + 1.2;
		if (!down) {
			way = Flight.steer(way, new Vec3(way.x, -1.6, way.z), Math.min(1.3, way.length() + 0.02), 0.035);
			Vec3 next = position().add(way);
			setPos(next.x, Math.max(next.y, ground(next) + 1), next.z);
			setYRot(Flight.yaw(way));
			setXRot(Flight.pitch(way));
			yBodyRot = yHeadRot = getYRot();
		} else if (deathTime < 1000) {
			// Down: a moment of dust, then nothing.
			deathTime = 1000;
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 3f, 0.6f);
		}
		if (deathTime % 3 == 0) {
			Vec3 at = trail.at(random.nextDouble() * LENGTH);
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 1.5, 1, 1.5, 0);
		}
		if (deathTime < 1030 && (down || deathTime < 160)) return;
		for (double back = 0; back < LENGTH; back += 3) {
			Vec3 at = trail.at(back);
			level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 14, 1.4, 1, 1.4, 0.04);
		}
		remove(RemovalReason.KILLED);
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.ENDER_DRAGON_AMBIENT;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 260;
	}

	@Override
	protected float getSoundVolume() {
		return 3f;
	}

	@Override
	public float getVoicePitch() {
		return 0.5f + random.nextFloat() * 0.1f;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.ENDER_DRAGON_GROWL;
	}
}
