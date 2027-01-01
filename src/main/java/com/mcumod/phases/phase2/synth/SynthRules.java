package com.mcumod.phases.phase2.synth;

/** What keeps a synthetic body going, in points of energy a second out of a hundred, and what mends it, in points of health. */
public final class SynthRules {

	public enum Metal { IRON, TITANIUM, VIBRANIUM }

	/** Points one drink of redstone is worth. */
	public static final float REDSTONE = 15f;
	/** In a cradle, or next to it: health and energy a second. */
	public static final float CRADLE_MENDS = 1f, CRADLE_FEEDS = 5f;
	/** Ticks between two repairs by hand; ticks lightning stuns a body it has just filled. */
	public static final int BETWEEN = 20, STUNNED = 60;
	private static final float TRICKLE = 0.2f, SUN = 2f, STONE = 1.5f, REACTOR = 1.5f;

	private SynthRules() {
	}

	/** @param ranks of what he learnt of the light */
	static float vision(boolean sun, boolean stone, int ranks) {
		return TRICKLE + ((sun ? SUN : 0) + (stone ? STONE : 0)) * (1 + 0.25f * ranks);
	}

	static float ultron(boolean reactor) {
		return TRICKLE + (reactor ? REACTOR : 0);
	}

	/** What the stones in his chest feed Ultron. */
	static float infinite(int stones) {
		return stones;
	}

	static float mends(Metal metal, int ranks) {
		return switch (metal) {
			case IRON -> 3f;
			case TITANIUM -> 6f;
			case VIBRANIUM -> 15f;
		} * (1 + 0.5f * ranks);
	}

	/** Share of his health Ultron has in the drone he leaps into. @param drone share of its own it had */
	static float leaps(float drone, int ranks) {
		return Math.min(1f, drone * (0.3f + 0.15f * ranks));
	}

	static double leapRange(int ranks) {
		return 32 + 16 * ranks;
	}

	/** The last one first, each of them once, and no more than that many. */
	static java.util.List<String> remembered(java.util.List<String> before, String name, int most) {
		return java.util.stream.Stream.concat(java.util.stream.Stream.of(name), before.stream().filter(one -> !one.equalsIgnoreCase(name))).limit(most).toList();
	}
}
