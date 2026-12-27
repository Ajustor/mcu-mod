package com.mcumod.phases.ultron.entity;

import com.mcumod.core.combat.Combat;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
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

/** A piece of the street Ultron holds in the air: it rises, hangs there, then comes down on a ring. No block is missing for it, none is hit. */
public class Debris extends Entity {

	private static final int FALLS = 7;
	private Vec3 mark = Vec3.ZERO, from = Vec3.ZERO, top = Vec3.ZERO;
	private int hangs = 40;
	private UUID thrower;

	public Debris(EntityType<? extends Debris> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** @param in ticks before it leaves for its mark */
	static void lift(ServerLevel level, Ultron by, Vec3 mark, int in) {
		Debris one = new Debris(UltronEntities.ULTRON_DEBRIS, level);
		double angle = by.getRandom().nextDouble() * Math.PI * 2, far = 1.6 + by.getRandom().nextDouble() * 1.6;
		one.from = by.position().add(Math.cos(angle) * far, -0.6, Math.sin(angle) * far);
		one.top = one.from.add(0, 4.2 + by.getRandom().nextDouble() * 1.6, 0);
		one.mark = mark;
		one.hangs = in;
		one.thrower = by.getUUID();
		one.snapTo(one.from.x, one.from.y, one.from.z, by.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(one);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		if (tickCount <= hangs) {
			double t = Math.min(1, tickCount / 22.0), rise = 1 - (1 - t) * (1 - t);
			Vec3 at = from.lerp(top, rise);
			setPos(at.x, at.y + Math.sin(tickCount * 0.25) * 0.12, at.z);
			if (tickCount % 3 == 0) UltronDrone.ring(level, mark, UltronRules.FALLS, 1 - tickCount / (double) hangs);
			return;
		}
		double t = Math.min(1, (tickCount - hangs) / (double) FALLS);
		Vec3 at = top.lerp(mark, t * t);
		setPos(at.x, at.y, at.z);
		if (t < 1) return;
		level.sendParticles(ParticleTypes.EXPLOSION, mark.x, mark.y + 0.5, mark.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mark.x, mark.y + 0.2, mark.z, 6, 0.8, 0.1, 0.8, 0.01);
		level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 1.4f, 0.6f);
		if (level.getEntity(thrower) instanceof Ultron by) {
			for (LivingEntity e : Combat.around(by, new AABB(mark, mark).inflate(UltronRules.FALLS, 2, UltronRules.FALLS))) {
				if (e.position().subtract(mark).horizontalDistance() > UltronRules.FALLS) continue;
				if (e.hurtServer(level, damageSources().mobAttack(by), UltronRules.DEBRIS)) Combat.knock(e, e.position().subtract(mark), 0.3, 0.35);
			}
		}
		discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
