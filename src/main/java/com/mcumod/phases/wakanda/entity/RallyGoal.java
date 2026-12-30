package com.mcumod.phases.wakanda.entity;

import com.mcumod.phases.outriders.Assaults;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * While the city is attacked its guards gather behind the gate, all but those of the throne and of the mine. They go out through the dome
 * after whoever they see, which comes first, and walk back in here when nobody is left within their reach.
 */
class RallyGoal extends Goal {

	private final Wakandan guard;
	private Vec3 to;

	RallyGoal(Wakandan guard) {
		this.guard = guard;
		setFlags(EnumSet.of(Flag.MOVE));
	}

	@Override
	public boolean canUse() {
		to = guard.level() instanceof ServerLevel level && guard.base() != null ? Assaults.rally(level, guard.base(), guard.post()) : null;
		return to != null;
	}

	@Override
	public void stop() {
		guard.getNavigation().stop();
	}

	@Override
	public void tick() {
		if (guard.position().distanceTo(to) > 4) {
			if ((guard.tickCount + guard.getId()) % 20 == 0 || guard.getNavigation().isDone()) guard.getNavigation().moveTo(to.x, to.y, to.z, 1.25);
		} else guard.getLookControl().setLookAt(to.x, to.y + 3, to.z + 20);
	}
}
