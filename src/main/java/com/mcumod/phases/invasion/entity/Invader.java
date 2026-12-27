package com.mcumod.phases.invasion.entity;

import com.mcumod.phases.invasion.Invasions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Whoever came through the hole. Those of an invasion are on its list, and go when it does not know them any more: the hole may
 * have been shut while they were asleep, far from everybody. Those out of a command are nobody's, and stay.
 */
public interface Invader {

	/** Belongs to the invasion of its level from now on. */
	void enlist();

	boolean isEnlisted();

	/** Once a second. */
	default void rollCall(LivingEntity self) {
		if (isEnlisted() && self.tickCount % 20 == 1 && !self.isDeadOrDying() && self.level() instanceof ServerLevel level && !Invasions.isEnlisted(level, self.getUUID())) self.discard();
	}

	default void struckOff(LivingEntity self) {
		if (isEnlisted() && self.level() instanceof ServerLevel level) Invasions.fell(level, self.getUUID());
	}

	static boolean isOne(Entity entity) {
		return entity instanceof Invader || entity instanceof LeviathanPart;
	}
}
