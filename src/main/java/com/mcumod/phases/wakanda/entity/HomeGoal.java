package com.mcumod.phases.wakanda.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * A guard whom a fight has led away walks straight back to its post, from as far as that was. When something keeps it from getting on, it
 * leaves that for a while to the goals after this one, which look for another way at random.
 */
class HomeGoal extends Goal {

	private static final int LOOKS = 10, STANDS = 3, GIVES_UP = 100;

	private final Wakandan guard;
	private Vec3 home = Vec3.ZERO, mark = Vec3.ZERO;
	private int clock, stands, again;

	HomeGoal(Wakandan guard) {
		this.guard = guard;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	private double away() {
		return guard.position().distanceTo(home);
	}

	@Override
	public boolean canUse() {
		if (guard.post() < 0 || !guard.hasHome() || guard.getTarget() != null || guard.tickCount < again) return false;
		home = Vec3.atBottomCenterOf(guard.getHomePosition());
		return away() > guard.getHomeRadius() + 0.5;
	}

	/** Until it stands there, or in the middle of the place it strolls about in. */
	@Override
	public boolean canContinueToUse() {
		return guard.getTarget() == null && guard.tickCount >= again && away() > guard.getHomeRadius() * 0.8;
	}

	@Override
	public void start() {
		clock = stands = 0;
		mark = guard.position();
	}

	@Override
	public void stop() {
		guard.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (clock++ % LOOKS != 0) return;
		guard.getNavigation().moveTo(home.x, home.y, home.z, 1.1);
		stands = clock > 1 && guard.position().distanceTo(mark) < 0.5 ? stands + 1 : 0;
		mark = guard.position();
		if (stands >= STANDS) again = guard.tickCount + GIVES_UP;
	}
}
