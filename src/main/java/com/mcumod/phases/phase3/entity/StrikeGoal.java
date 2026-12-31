package com.mcumod.phases.phase3.entity;

import com.mcumod.phases.story.entity.Trooper;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

/** Runs up to somebody and strikes once, the way set before the blow lands; or, with a rifle in hand, only shoves away whoever is already there. */
final class StrikeGoal extends Goal {

	/** How far a blade reaches, and the butt of a rifle; from when they no longer turn. */
	static final double BLADE = 2.6, BUTT = 2.2;
	private static final int SET = 5, BLADE_REST = 16, BUTT_REST = 50;

	private final OutworldSoldier mob;
	private final boolean rifle;
	private int clock = -1, rest;

	StrikeGoal(OutworldSoldier mob, boolean rifle) {
		this.mob = mob;
		this.rifle = rifle;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	/** @param away from them to the nearest of that body, @param ahead 1 right in front of them, 0 beside them */
	static boolean lands(double away, double ahead, double reach) {
		return away < 0.4 || away <= reach && ahead > 0.35;
	}

	private double reach() {
		return rifle ? BUTT : BLADE;
	}

	private boolean isThere(LivingEntity target) {
		return mob.distanceTo(target) - target.getBbWidth() / 2 < reach() - 0.3 && Math.abs(target.getY() - mob.getY()) < 2;
	}

	@Override
	public boolean canUse() {
		LivingEntity target = mob.getTarget();
		return target != null && target.isAlive() && (!rifle || mob.tickCount >= rest && isThere(target));
	}

	@Override
	public boolean canContinueToUse() {
		return clock >= 0 || !rifle && canUse();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void start() {
		clock = -1;
	}

	@Override
	public void stop() {
		if (clock >= 0) mob.act(Trooper.NONE);
		clock = -1;
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity target = mob.getTarget();
		if (clock >= 0) {
			clock++;
			if (target != null && clock < Outworlder.STRIKE_SIGN - SET) turn(target);
			if (clock == Outworlder.STRIKE_SIGN) mob.strike(reach(), rifle);
			if (clock < Outworlder.STRIKE_LASTS) return;
			clock = -1;
			rest = mob.tickCount + (rifle ? BUTT_REST : BLADE_REST) + mob.getRandom().nextInt(10);
			mob.act(Trooper.NONE);
			return;
		}
		if (target == null) return;
		mob.getLookControl().setLookAt(target, 30, 30);
		if (!isThere(target)) {
			if (mob.tickCount % 8 == 0 || mob.getNavigation().isDone()) mob.getNavigation().moveTo(target, 1.15);
			return;
		}
		mob.getNavigation().stop();
		if (mob.tickCount < rest) {
			mob.getMoveControl().strafe(-0.2f, (mob.getId() & 1) == 0 ? 0.4f : -0.4f);
			return;
		}
		clock = 0;
		turn(target);
		mob.act(Outworlder.STRIKE);
	}

	private void turn(LivingEntity target) {
		float yaw = (float) Math.toDegrees(Math.atan2(mob.getX() - target.getX(), target.getZ() - mob.getZ()));
		mob.setYRot(yaw);
		mob.setYBodyRot(yaw);
		mob.setYHeadRot(yaw);
		mob.getLookControl().setLookAt(target, 60, 60);
	}
}
