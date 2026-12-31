package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.core.combat.Combat;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A spike of dark matter: a red mark on the ground first, for as long as was said, then up at once, high enough for whoever hovers there, then back. Never saved. */
public class DarkLance extends Entity {

	private static final EntityDataAccessor<Integer> COMES = SynchedEntityData.defineId(DarkLance.class, EntityDataSerializers.INT);
	private UUID owner;
	private final Set<UUID> struck = new HashSet<>();

	public DarkLance(EntityType<? extends DarkLance> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** @param comes ticks before it is out */
	static void raise(ServerLevel level, LivingEntity by, Vec3 at, int comes) {
		DarkLance one = new DarkLance(SvartalfEntities.DARK_LANCE, level);
		one.owner = by.getUUID();
		one.entityData.set(COMES, comes);
		one.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(one);
	}

	public int comes() {
		return entityData.get(COMES);
	}

	/** Out of the ground, from 0 to 1. */
	public float height(float age) {
		return MalekithRules.lance(age - comes());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(COMES, MalekithRules.LANCE_SIGN);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		int age = tickCount - comes();
		if (age < 0) {
			if (tickCount % 4 == 1) level.sendParticles(new DustParticleOptions(Malekith.RED, 1.1f), getX(), getY() + 0.15, getZ(), 4, 0.5, 0.05, 0.5, 0);
			return;
		}
		if (age > MalekithRules.LANCE_LASTS + MalekithRules.LANCE_SINKS) {
			discard();
			return;
		}
		if (age == 0) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, 1f, 0.45f + getRandom().nextFloat() * 0.2f);
			level.sendParticles(new DustParticleOptions(Malekith.RED, 1.6f), getX(), getY() + 1.5, getZ(), 14, 0.35, 1.4, 0.35, 0);
		}
		if (age > 3 || !(level.getEntity(owner) instanceof LivingEntity by)) return;
		double wide = MalekithRules.LANCE_WIDE;
		for (LivingEntity e : Combat.around(by, new AABB(position(), position()).inflate(wide, 0, wide).expandTowards(0, MalekithRules.LANCE_HIGH, 0))) {
			if (e.position().subtract(position()).horizontalDistance() > wide + e.getBbWidth() / 2 || !struck.add(e.getUUID())) continue;
			if (e.hurtServer(level, damageSources().mobAttack(by), MalekithRules.LANCE)) Combat.knock(e, e.position().subtract(position()), 0.3, 0.45);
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
