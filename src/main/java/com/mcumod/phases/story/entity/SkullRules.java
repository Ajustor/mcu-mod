package com.mcumod.phases.story.entity;

/** The numbers of the Red Skull. No game class in here. */
public final class SkullRules {

	public static final double HEALTH = 220, MORE = 0.6;
	/** Of his attacks, before what the difficulty makes of them: at most half as much again. */
	public static final float VOLLEY = 4, LUNGE = 7, BURST = 8, BEAM = 1.5f;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int VOLLEY_SIGN = 20, LUNGE_SIGN = 22, BURST_SIGN = 32, BEAM_SIGN = 30;
	public static final int BEAM_LASTS = 50, BEAM_EVERY = 6;
	/** Radius of a mark on the ground. */
	public static final double MARK = 2.4;
	/** What he can lose in one second to one player: enough for anybody, and a snap of the fingers is still a fight. */
	private static final float PER_SECOND = 26;
	/** Beyond that, only a share of the blow counts, and no more than this much every second. */
	private static final float MORE_PER_SECOND = 10, SHARE = 1 / 3f;

	private float room = PER_SECOND, more = MORE_PER_SECOND;
	private long last = Long.MIN_VALUE;

	/** Every player more makes him tougher, by a little less than one player's worth. */
	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	public static boolean isSecondPhase(double health, double max) {
		return health <= max / 2;
	}

	/** Ticks of peace between two attacks. */
	public static int rest(boolean second) {
		return second ? 22 : 36;
	}

	/** How much of a blow he takes. What he can take comes back within a second. */
	public float absorb(float damage, int players, long tick) {
		float most = PER_SECOND * Math.max(1, players), beyond = MORE_PER_SECOND * Math.max(1, players);
		float back = last == Long.MIN_VALUE ? 1 : Math.min(1, Math.max(0, tick - last) / 20f);
		room = last == Long.MIN_VALUE ? most : Math.min(most, room + most * back);
		more = last == Long.MIN_VALUE ? beyond : Math.min(beyond, more + beyond * back);
		last = tick;
		float taken = Math.min(damage, room), extra = Math.min((damage - taken) * SHARE, more);
		room -= taken;
		more -= extra;
		return taken + extra;
	}

	/** Which attack comes next: never the same twice, and none that cannot reach. */
	public static int choose(int before, double away, boolean second, double roll) {
		int[] all = second ? new int[]{Trooper.VOLLEY, Trooper.LUNGE, Trooper.BURST, Trooper.BEAM} : new int[]{Trooper.VOLLEY, Trooper.LUNGE, Trooper.BURST};
		int[] fit = java.util.Arrays.stream(all).filter(a -> a != before && (a != Trooper.LUNGE || away < 9) && (a != Trooper.VOLLEY || away > 2.5)).toArray();
		return fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}
}
