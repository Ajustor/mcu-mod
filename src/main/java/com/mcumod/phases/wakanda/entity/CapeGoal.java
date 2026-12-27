package com.mcumod.phases.wakanda.entity;

import com.mcumod.core.combat.Combat;
import com.mcumod.phases.story.entity.Trooper;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;

/** Comes closer behind the cape, folds it to strike, and is open for as long as that takes. */
final class CapeGoal extends Goal {

	private static final int WIND_UP = 13, OPEN = 14, REST = 26;
	private static final double REACH = 3.1;

	private final Wakandan mob;
	private int clock = -1, rest;

	CapeGoal(Wakandan mob) {
		this.mob = mob;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return mob.getTarget() != null && mob.getTarget().isAlive();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void stop() {
		clock = -1;
		mob.act(Trooper.NONE);
		mob.cape(false);
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity target = mob.getTarget();
		if (target == null) return;
		mob.getLookControl().setLookAt(target, 30, 30);
		if (clock >= 0) {
			strike(target);
			return;
		}
		if (rest > 0) rest--;
		if (rest < REST - OPEN) mob.cape(true);
		if (mob.distanceTo(target) > REACH - 0.6) {
			if (mob.tickCount % 5 == 0) mob.getNavigation().moveTo(target, 1.05);
			return;
		}
		mob.getNavigation().stop();
		// Turned to them, or the cape covers nothing.
		mob.setYBodyRot(mob.getYHeadRot());
		if (rest > 0 || !mob.getSensing().hasLineOfSight(target)) return;
		clock = 0;
		mob.cape(false);
		mob.act(Trooper.WIND_UP);
	}

	private void strike(LivingEntity target) {
		if (++clock < WIND_UP) return;
		clock = -1;
		rest = REST;
		mob.act(Trooper.NONE);
		mob.level().playSound(null, mob.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, mob.getSoundSource(), 0.8f, 0.9f);
		if (mob.distanceTo(target) > REACH || !(mob.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
		if (target.hurtServer(level, mob.damageSources().mobAttack(mob), (float) mob.getAttributeValue(Attributes.ATTACK_DAMAGE))) Combat.knock(target, target.position().subtract(mob.position()), 0.45, 0.2);
	}
}
