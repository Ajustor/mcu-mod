package com.mcumod.phases.phase2.stone;

/** The numbers of what the Mind, the Power and the Space do, without the game. */
public final class StoneRules {

	/** How many times larger the Power makes its bearer. */
	public static final double GIANT = 3;
	/** How far the Space sends somebody, and how many ways it tries. */
	public static final double EXILE = 100;
	public static final int WAYS = 24;
	private static final double LANCE = 2.5, GROWS = 1.14, PULL = 0.9;
	private static final float PLAYERS = 0.5f;

	private StoneRules() {
	}

	static float damage(float damage, boolean player) {
		return player ? damage * PLAYERS : damage;
	}

	/** Ticks until the lance is at that distance: never none. */
	public static int lanceReaches(double far) {
		return Math.max(1, (int) Math.ceil(far / LANCE));
	}

	/** How far from the hand it is then: there, and back. */
	public static double lance(int tick, double far) {
		int there = lanceReaches(far);
		return far * Math.max(0, tick <= there ? tick : 2 * there - tick) / there;
	}

	static double grown(double now, double goal) {
		return goal > now ? Math.min(goal, now * GROWS) : Math.max(goal, now / GROWS);
	}

	/** One of the ways around, from that angle on: x and z. */
	static double[] exile(int way, double from) {
		double angle = from + way * 2 * Math.PI / WAYS;
		return new double[] {Math.cos(angle) * EXILE, Math.sin(angle) * EXILE};
	}

	/** How fast something that far away comes, in blocks a tick. */
	static double pull(double away) {
		return Math.min(PULL, away * 0.3);
	}
}
