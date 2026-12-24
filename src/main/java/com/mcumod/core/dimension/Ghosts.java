package com.mcumod.core.dimension;

import java.util.Set;
import net.minecraft.world.entity.Entity;

/** On a player's own game: the people of the real world they see from the Mirror Dimension, and cannot touch. */
public final class Ghosts {

	private static volatile Set<Integer> ids = Set.of();

	private Ghosts() {
	}

	public static void set(Iterable<Integer> seen) {
		Set<Integer> now = new java.util.HashSet<>();
		seen.forEach(now::add);
		ids = now;
	}

	public static boolean isGhost(Entity entity) {
		return !ids.isEmpty() && entity.level().isClientSide() && ids.contains(entity.getId());
	}
}
