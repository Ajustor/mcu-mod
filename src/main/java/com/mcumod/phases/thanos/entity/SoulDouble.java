package com.mcumod.phases.thanos.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.entity.Trooper;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the doubles the Soul Stone draws out of Thanos: it walks up to somebody and strikes, lightly. The first blow puts it out. */
public class SoulDouble extends Trooper implements Enemy {

	private static final int LASTS = 260, SIGN = 18, AGAIN = 34;
	private Thanos master;
	private int clock;

	public SoulDouble(EntityType<? extends SoulDouble> type, Level level) {
		super(type, level);
		xpReward = 0;
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, ThanosRules.SOULS).add(Attributes.FOLLOW_RANGE, 40);
	}

	static void cast(ServerLevel level, Thanos by, Vec3 at, LivingEntity target) {
		SoulDouble one = new SoulDouble(ThanosEntities.DOUBLE, level);
		one.master = by;
		one.setTarget(target);
		one.snapTo(at.x, at.y, at.z, by.getYRot(), 0);
		level.addFreshEntity(one);
		one.puff(level);
	}

	@Override
	public boolean isHydra() {
		return false;
	}

	@Override
	protected boolean isStranger() {
		return true;
	}

	private void puff(ServerLevel level) {
		level.sendParticles(new DustParticleOptions(ThanosRules.light(ThanosRules.SOUL), 1.8f), getX(), getY() + 1.2, getZ(), 18, 0.4, 0.9, 0.4, 0);
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		LivingEntity target = getTarget();
		if (master == null || !master.isAlive() || master.isRemoved() || tickCount > LASTS || target == null || !target.isAlive()) {
			puff(level);
			discard();
			return;
		}
		getLookControl().setLookAt(target, 40, 40);
		clock++;
		if (action() == ThanosRules.SWEEP) {
			if (clock == SIGN && distanceTo(target) < 3.6 && Combat.canHit(this, target)) target.hurtServer(level, damageSources().mobAttack(master), ThanosRules.SOULS);
			if (clock > SIGN + 10) act(NONE);
		} else if (distanceTo(target) < 3 && clock > AGAIN) {
			getNavigation().stop();
			clock = 0;
			act(ThanosRules.SWEEP);
		} else if (tickCount % 6 == 0) getNavigation().moveTo(target, 1.1);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() instanceof Thanos || source.getEntity() instanceof SoulDouble || isRemoved()) return false;
		puff(level);
		discard();
		return true;
	}
}
