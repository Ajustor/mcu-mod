package com.mcumod.phases.phase2.stone;

import java.util.ArrayList;
import java.util.List;

/** The numbers of what the stones do, without the game. */
public final class StoneRules {

	/** How many times larger the Power makes its bearer. */
	public static final double GIANT = 3;
	/** How far the Space sends somebody, and how many ways it tries. */
	public static final double EXILE = 100;
	public static final int WAYS = 24;
	private static final double LANCE = 2.5, GROWS = 1.14, PULL = 0.9;
	private static final float PLAYERS = 0.5f;

	/** The wall of the Reality: blocks across, blocks high, and how far ahead. */
	static final int WALL_WIDE = 7, WALL_HIGH = 4, WALL_AWAY = 3;
	/** How long a blow can still be undone, and how long those one beat still count. In ticks. */
	static final int FRESH = 100, MINUTE = 1200;
	private static final float EACH = 3, MOST = 20;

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

	/** From the feet of whoever looks that way, one of the four: x, y and z of each block. */
	static List<int[]> wall(int dx, int dz) {
		List<int[]> all = new ArrayList<>();
		for (int up = 0; up < WALL_HIGH; up++) for (int side = -WALL_WIDE / 2; side <= WALL_WIDE / 2; side++) {
			all.add(new int[] {dx * WALL_AWAY - dz * side, up, dz * WALL_AWAY + dx * side});
		}
		return all;
	}

	/** Of a blow, what stays with whoever is bound to somebody else. */
	static float kept(float damage) {
		return damage / 2;
	}

	/** And what the other one takes. Those too strong to be told what to do never die of it. */
	static float passed(float damage, boolean player, boolean strong, float health) {
		float passed = damage(damage - kept(damage), player);
		return strong ? Math.max(0, Math.min(passed, health - 1)) : passed;
	}

	static float harvest(int beaten) {
		return Math.min(MOST, beaten * EACH);
	}

	static boolean isFresh(int blow, int now) {
		return now - blow <= FRESH;
	}
}
