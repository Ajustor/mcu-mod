package com.mcumod.phases.story.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Comes within range, stops to take aim for all to see, fires at where the target was a moment before, and moves on. */
public final class ShootGoal extends Goal {

	/** The aim is taken that long before the shot: whoever steps aside then is missed. */
	private static final int LOCKED = 4;

	private final Trooper mob;
	private final int pose, windUp, rest;
	private final double speed, range;
	private int reload, aiming = -1, lost, side = 1;
	private Vec3 at;

	/** @param pose what is shown while aiming */
	public ShootGoal(Trooper mob, int pose, int windUp, int rest, double speed, double range) {
		this.mob = mob;
		this.pose = pose;
		this.windUp = windUp;
		this.rest = rest;
		this.speed = speed;
		this.range = range;
		this.reload = rest / 2;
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
		aiming = -1;
		mob.act(Trooper.NONE);
		mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity target = mob.getTarget();
		if (target == null) return;
		boolean seen = mob.getSensing().hasLineOfSight(target);
		lost = seen ? 0 : lost + 1;
		double away = mob.distanceTo(target);
		if (reload > 0) reload--;
		if (aiming >= 0) {
			aim(target);
			return;
		}
		mob.getLookControl().setLookAt(target, 30, 30);
		if (seen && reload == 0 && away < range) {
			aiming = 0;
			mob.getNavigation().stop();
			mob.act(pose);
			return;
		}
		if (away > range * 0.75 || lost > 10) {
			if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target, speed);
			return;
		}
		// Never a still target either; and no closer than they have to be.
		mob.getNavigation().stop();
		if (mob.getRandom().nextInt(40) == 0) side = -side;
		mob.getMoveControl().strafe(away < 5 ? -0.6f : 0f, side * 0.4f);
	}

	private void aim(LivingEntity target) {
		aiming++;
		if (aiming <= windUp - LOCKED) at = target.getBoundingBox().getCenter();
		mob.getLookControl().setLookAt(at.x, at.y, at.z, 60, 60);
		if (aiming < windUp) return;
		aiming = -1;
		reload = rest + mob.getRandom().nextInt(10);
		mob.act(Trooper.NONE);
		if (mob.distanceTo(target) < range + 6) mob.shoot(target, at);
	}
}
