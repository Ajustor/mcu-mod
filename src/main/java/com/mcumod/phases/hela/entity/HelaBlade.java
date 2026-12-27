package com.mcumod.phases.hela.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.phase3.entity.Asgardian;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Blades that come out of the ground: a green crack first, for as long as was said, then all of them at once, then back. The
 * ground is as it was before. They are Hela's, or of whoever holds her sword.
 */
public class HelaBlade extends Entity {

	public static final int GREEN = 0x3FD494;
	/** Ticks they take to go back into the ground. */
	public static final int SINKS = 9;
	private static final EntityDataAccessor<Integer> COMES = SynchedEntityData.defineId(HelaBlade.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LASTS = SynchedEntityData.defineId(HelaBlade.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(HelaBlade.class, EntityDataSerializers.FLOAT);

	private UUID owner;
	private float damage;
	/** One of a wall: it hurts for as long as it stands, and throws back. */
	private Vec3 wall;
	/** Meant for the guards of Asgard: it comes without a warning, and goes through nobody else. */
	private boolean forGuards;
	private final Set<UUID> struck = new HashSet<>();

	public HelaBlade(EntityType<? extends HelaBlade> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/**
	 * @param comes ticks before they are out
	 * @param size  1 for as tall as somebody
	 * @param wall  across which way they stand in a row, null for blades of their own
	 */
	public static HelaBlade raise(ServerLevel level, LivingEntity by, Vec3 at, int comes, int lasts, float size, float damage, Vec3 wall) {
		HelaBlade one = new HelaBlade(HelaEntities.GROUND_BLADE, level);
		one.owner = by.getUUID();
		one.damage = damage;
		one.wall = wall;
		one.entityData.set(COMES, comes);
		one.entityData.set(LASTS, lasts);
		one.entityData.set(SIZE, size);
		one.snapTo(at.x, at.y, at.z, wall == null ? level.getRandom().nextFloat() * 360 : wall.x != 0 ? 90 : 0, 0);
		level.addFreshEntity(one);
		return one;
	}

	HelaBlade forGuards() {
		forGuards = true;
		return this;
	}

	/** The ground there, a few steps higher or lower at most. Null when there is none, or no room above it. */
	public static Vec3 floor(ServerLevel level, double x, double y, double z) {
		BlockPos from = BlockPos.containing(x, y + 0.2, z);
		for (int i = 0; i <= 6; i++) {
			BlockPos feet = from.above(i % 2 == 0 ? -i / 2 : (i + 1) / 2);
			if (!level.isLoaded(feet) || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
			if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return new Vec3(x, feet.getY(), z);
		}
		return null;
	}

	public boolean isOf(LivingEntity one) {
		return one.getUUID().equals(owner);
	}

	public int comes() {
		return entityData.get(COMES);
	}

	public int lasts() {
		return entityData.get(LASTS);
	}

	public float size() {
		return entityData.get(SIZE);
	}

	/** Out of the ground, from 0 to 1. */
	public float height(float age) {
		float t = age - comes();
		if (t <= 0) return 0;
		float out = Math.min(1f, t / 2.5f), back = Math.clamp((t - lasts()) / SINKS, 0f, 1f);
		return out * (1 - back * back);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(COMES, 20);
		builder.define(LASTS, 16);
		builder.define(SIZE, 1f);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		int age = tickCount - comes();
		if (age < 0) {
			if (tickCount % 5 == 1) level.sendParticles(new DustParticleOptions(GREEN, 0.9f), getX(), getY() + 0.1, getZ(), 2, 0.25 * size(), 0.05, 0.25 * size(), 0);
			return;
		}
		if (age > lasts() + SINKS) {
			discard();
			return;
		}
		if (age == 0) {
			level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.6, getZ(), 6, 0.2, 0.5, 0.2, 0.15);
			// A row of them is one sound, not twenty.
			if (wall == null || getRandom().nextInt(6) == 0) level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1f, 0.55f + getRandom().nextFloat() * 0.2f);
		}
		if (age > lasts() || age > 3 && wall == null) return;
		if (!(level.getEntity(owner) instanceof LivingEntity by)) return;
		double wide = (wall == null ? HelaRules.SPIKES : 0.72) * size(), high = 2.1 * size();
		for (LivingEntity e : Combat.around(by, new AABB(position(), position()).inflate(wide, 0, wide).expandTowards(0, high, 0))) {
			if (forGuards && !(e instanceof Asgardian one && one.role() == Asgardian.Role.GUARD)) continue;
			if (wall == null && e.position().subtract(position()).horizontalDistance() > wide + e.getBbWidth() / 2 || !struck.add(e.getUUID()) && wall == null) continue;
			if (wall != null && e.damageCooldownTime > 10) continue;
			DamageSource source = by instanceof Player player ? damageSources().playerAttack(player) : damageSources().mobAttack(by);
			if (!e.hurtServer(level, source, damage)) continue;
			// Back to the side they came from; or up, for those they came out under.
			if (wall == null) Combat.knock(e, e.position().subtract(position()), 0.25, 0.42);
			else Combat.knock(e, wall.scale(wall.dot(e.position().subtract(position())) < 0 ? -1 : 1), 0.5, 0.2);
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96 * 96;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
