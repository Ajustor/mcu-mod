package com.mcumod.phases.ultron.entity;

/** The numbers of Ultron. No game class in here. */
public final class UltronRules {

	public static final double HEALTH = 280, MORE = 0.6;
	/** Of his attacks, before what the difficulty makes of them: at most half as much again. */
	public static final float SWEEP = 6, DEBRIS = 7, BOUND = 8;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int SWEEP_SIGN = 30, CALL_SIGN = 34, MAGNET_SIGN = 42, BOUND_SIGN = 24;
	/** How long the ray takes to cross, how wide it goes in degrees. */
	public static final int SWEEP_LASTS = 36;
	public static final double ARC = 110;
	/** Ticks in the air, and how far around he lands on. */
	public static final int BOUND_LASTS = 16;
	public static final double LANDS = 3.4, FALLS = 2.1;
	/** How long his mind is out of any body of his, and what he comes back with. */
	public static final int AWAY = 340;
	private static final double CAUGHT = 0.36, SAFE = 0.6;
	/** Of his drones around him before he calls more. */
	public static final int COMPANY = 3;

	private UltronRules() {
	}

	/** Every player more makes him tougher, by a little less than one player's worth. */
	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	public static int rest(boolean second) {
		return second ? 22 : 36;
	}

	/** Part of his strength the second body has. @param caught whether the drone he fled into was shot down in time */
	public static double returnsWith(boolean caught) {
		return caught ? CAUGHT : SAFE;
	}

	public static int debris(boolean second, int players) {
		return Math.min(7, (second ? 4 : 2) + Math.max(1, players));
	}

	public static int calls(boolean second, int players) {
		return Math.min(4, (second ? 2 : 1) + Math.max(1, players));
	}

	/** Where the ray points, in degrees from the middle of its way. @param side which one it starts from, 1 or -1 */
	public static double angle(int since, int side) {
		return side * ARC * (Math.clamp(since / (double) SWEEP_LASTS, 0, 1) - 0.5);
	}

	/** Which attack comes next: never the same twice, none that cannot reach, and no crowd. */
	public static int choose(int before, double away, int company, double roll) {
		int[] all = {Ultron.SWEEP, Ultron.MAGNET, Ultron.COIL, Ultron.CALL};
		int[] fit = java.util.Arrays.stream(all).filter(a -> a != before && (a != Ultron.COIL || away > 3.5) && (a != Ultron.CALL || company < COMPANY)).toArray();
		return fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}
}
