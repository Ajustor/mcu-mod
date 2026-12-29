package com.mcumod.client.assistant.voice;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a voice comes from: a speaker on a wall. */
public record Place(ResourceKey<Level> level, Vec3 at) {

	/** Blocks around which it is as loud as in the ear, and beyond which nothing is left of it. */
	private static final double FULL = 5, NOTHING = 24;

	/** How much of it is left there, between 0 and 1. */
	float carries(ResourceKey<Level> where, Vec3 ear) {
		if (!where.equals(level)) return 0;
		return (float) Math.clamp((NOTHING - at.distanceTo(ear)) / (NOTHING - FULL), 0, 1);
	}
}
