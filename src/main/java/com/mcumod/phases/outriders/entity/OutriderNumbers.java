package com.mcumod.phases.outriders.entity;

/** The numbers of the Outriders and of their two lieutenants. No game class in here. */
public final class OutriderNumbers {

	public static final double HEALTH = 24, GIANT = 170, LANCE = 130, MORE = 0.6;
	/** Of their blows, before what the difficulty makes of them. */
	public static final float CLAW = 4, LEAP = 5, SLAM = 8, HAMMER = 7, SWEEP = 6, BOLT = 4, THRUST = 7, DIVE = 7;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int CLAW_SIGN = 9, LEAP_SIGN = 16, SLAM_SIGN = 30, HAMMER_SIGN = 24, SWEEP_SIGN = 18, BOLT_SIGN = 22, THRUST_SIGN = 18, DIVE_SIGN = 20;
	/** From when the aim no longer changes: time to step aside. */
	public static final int SET = 7;
	/** How far the hammer goes on its chain, and ticks to get there. */
	public static final double CHAIN = 17;
	public static final int CHAIN_OUT = 12;
	/** What the blows of the guards of the city are worth on them: they help to hold it, they do not hold it alone. */
	public static final float GUARDS = 0.35f;
	public static final double SLAMS = 5, SWEEPS = 4.4, DIVES = 3;

	/** Of a lieutenant's health, what the guards never take: whoever came to hold the city has to finish it. */
	public static final double SPARED = 0.3;

	/** Whoever is that far over the giant is not on the ground he strikes. */
	public static final double ALOFT = 4;

	private OutriderNumbers() {
	}

	/** What a blow of a guard takes from a lieutenant: little, and nothing once they are worn out. */
	public static float guards(float amount, double health, double most) {
		return (float) Math.clamp(health - most * SPARED, 0, amount * GUARDS / 2);
	}

	/** Every player more makes them tougher, by a little less than one player's worth. */
	public static double health(double alone, int players) {
		return alone * (1 + MORE * Math.max(0, players - 1));
	}

	/**
	 * What the giant does next.
	 *
	 * @param before what he did last: never the same twice but the sweep, when somebody stays under him
	 * @param dice   from 0 to 1
	 */
	public static int giant(int before, double away, double over, double dice) {
		if (jumps(away, over)) return CullObsidian.SLAM;
		if (away < 4.2) return before == CullObsidian.SWEEP || dice < 0.45 ? CullObsidian.SLAM : CullObsidian.SWEEP;
		if (away < 8) return before == CullObsidian.SLAM || dice < 0.4 ? CullObsidian.HURL : CullObsidian.SLAM;
		return CullObsidian.HURL;
	}

	/** Too high for his chain: he jumps up there to strike. */
	public static boolean jumps(double away, double over) {
		return over > ALOFT && away > CHAIN;
	}

	/** What she does next. */
	public static int lance(int before, double away, double dice) {
		if (away < 6) return before == Proxima.THRUST ? dice < 0.5 ? Proxima.DIVE : Proxima.BOLTS : Proxima.THRUST;
		if (away < 14) return before != Proxima.DIVE && dice < 0.5 ? Proxima.DIVE : before == Proxima.BOLTS && away < 9 ? Proxima.THRUST : Proxima.BOLTS;
		return Proxima.BOLTS;
	}

	/** How much of its chain is out, 0 to 1: fast at first, held back at the end, then pulled in. Less than 0 once it is back. */
	public static double chain(double ticks) {
		if (ticks <= CHAIN_OUT) return Math.sin(Math.PI / 2 * ticks / CHAIN_OUT);
		double back = (ticks - CHAIN_OUT - 3) / (CHAIN_OUT + 2.0);
		return back <= 0 ? 1 : 1 - back * back * back - 1e-9;
	}
}
