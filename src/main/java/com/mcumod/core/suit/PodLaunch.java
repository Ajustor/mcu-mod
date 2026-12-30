package com.mcumod.core.suit;

/**
 * The pod of the Mark VII leaving its ramp: one clock, in ticks, that runs up to take it off and back down to 0 to set it down, over the very
 * same path. The clamps open, the jets light, it rises straight up; from {@link #CLEAR} on it is in the air, see {@link PodFlight}. No
 * Minecraft types, unit-tested.
 */
public final class PodLaunch {

	/** The upper clamps let go, then the lower ones; the jets light. */
	public static final float UPPER = 1f, LOWER = 4f, IGNITE = 8f;
	/** Ticks a clamp takes. */
	private static final float OPENS = 7f;
	/** It leaves its ramp; it is well above it. On the way back it is over its ramp at CLEAR, on it at LIFT, and held at 0. */
	public static final int LIFT = 16, CLEAR = 38;
	/** Blocks a tick, straight up, when it is clear; how high it is then. */
	public static final float SPEED = 1f, HIGH = SPEED * (CLEAR - LIFT) / 3f;
	/** Blocks above its ramp from which its jets raise no more smoke there. */
	private static final float SMOKE = 4f;

	private PodLaunch() {
	}

	/** Where that clock is. @param ticks since it began @param last where it ends, or begins when it comes home */
	public static float at(float ticks, int last, boolean lands) {
		return Math.clamp(lands ? last - ticks : ticks, 0f, last);
	}

	/** How far a pair of clamps is open, 0 to 1. */
	public static float clamp(boolean upper, float t) {
		float from = upper ? UPPER : LOWER;
		return CaseSequence.ease(t, from, from + OPENS);
	}

	/** How high it is above its ramp, in blocks: hardly moving at first, then faster and faster. */
	public static float rise(float t) {
		float k = Math.max(0f, t - LIFT) / (CLEAR - LIFT);
		return HIGH * k * k * k;
	}

	/** How hard its jets push: they catch, die down for an instant, then push for good. */
	public static float jets(float t) {
		float since = t - IGNITE;
		if (since < 0f) return 0f;
		if (since < 1.5f) return 0.35f;
		return since < 2.5f ? 0.15f : 0.35f + 0.65f * CaseSequence.ease(t, IGNITE + 2.5f, LIFT);
	}

	/** How much smoke they raise on the grid, 0 to 1. */
	public static float smoke(float t) {
		return jets(t) * Math.max(0f, 1f - rise(t) / SMOKE);
	}

	/** Something is about to move, or moves: the ramp says so to whoever stands on it. */
	public static boolean warns(float t) {
		return t > 0f && t < CLEAR;
	}
}
