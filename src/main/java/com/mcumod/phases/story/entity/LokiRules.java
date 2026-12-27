package com.mcumod.phases.story.entity;

/** The numbers of Loki, and where he and his doubles may stand. No game class in here. */
public final class LokiRules {

	public static final double HEALTH = 240, MORE = 0.6;
	/** Of his attacks, before what the difficulty makes of them: at most half as much again. */
	public static final float DAGGER = 4, STRIKE = 7, GRIP = 3;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int THROW_SIGN = 20, STRIKE_SIGN = 24, SPLIT_SIGN = 24, SWAY_SIGN = 48;
	/** Seen through: how long he is at one's mercy. How long his doubles last when nobody finds him. */
	public static final int STAGGERED = 44, SPLIT_LASTS = 220;
	/** Between two daggers of the same hand, in degrees: the outer ones pass by whoever stands still, the middle one by whoever steps aside. */
	public static final double FAN = 15;
	/** Half the width of the terrace he keeps to, and how much its corners are cut. */
	public static final int EDGE = 11, CORNERS = 19;

	private LokiRules() {
	}

	/** Every player more makes him tougher, by a little less than one player's worth. */
	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	/** Ticks of peace between two attacks. */
	public static int rest(boolean second) {
		return second ? 24 : 38;
	}

	/** How many doubles: one more for every player beyond the first, never a crowd. */
	public static int doubles(boolean second, int players) {
		return Math.min(6, (second ? 4 : 2) + Math.max(0, players - 1));
	}

	/**
	 * Which attack comes next. While his doubles stand he only does what they can pretend to; without them he makes some as soon
	 * as he has done anything else.
	 *
	 * @param before the last one
	 */
	public static int choose(int before, double away, boolean second, boolean split, double roll) {
		int near = Trooper.LUNGE, far = Trooper.THROW;
		if (split) return away > 9 || away > 3 && (before == near || before != far && roll < 0.5) ? far : near;
		if (before != Trooper.SPLIT && (before == near || before == far || before == Trooper.SWAY) && roll < (second ? 0.45 : 0.55)) return Trooper.SPLIT;
		if (second && before != Trooper.SWAY && roll > 0.6) return Trooper.SWAY;
		return away > 9 || before == near ? far : before == far ? near : roll < 0.4 ? near : far;
	}

	/** Whether that is on the terrace, well away from its edge. Counted from its middle. */
	public static boolean holds(double x, double z) {
		return Math.abs(x) <= EDGE && Math.abs(z) <= EDGE && Math.abs(x) + Math.abs(z) <= CORNERS;
	}

	/** The nearest place, or nearly, that is. */
	public static double[] keep(double x, double z) {
		double cx = Math.clamp(x, -EDGE, EDGE), cz = Math.clamp(z, -EDGE, EDGE), sum = Math.abs(cx) + Math.abs(cz);
		double part = sum > CORNERS ? CORNERS / sum : 1;
		return new double[]{cx * part, cz * part};
	}

	/** The places of a circle around somebody, each brought back onto the terrace. */
	public static double[][] ring(double x, double z, int count, double radius, double turn) {
		double[][] all = new double[count][];
		for (int i = 0; i < count; i++) {
			double angle = turn + Math.PI * 2 * i / count;
			all[i] = keep(x + Math.cos(angle) * radius, z + Math.sin(angle) * radius);
		}
		return all;
	}
}
