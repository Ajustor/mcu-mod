package com.mcumod.phases.cosmic;

/** What the light of a star is worth in somebody: plain numbers, no game class. */
public final class CosmicRules {

	public static final float FULL = 300, PLAYERS = 0.5f;
	/** What comes back each second by itself, and how many times more in space, where nothing stands before the stars. */
	public static final float RETURNS = 4, IN_SPACE = 3;

	public static final double RANGE = 32;
	public static final float BLAST = 7.5f;

	/** Energy for each point of damage that would have hurt, and the most one blow may give. */
	private static final float TAKES = 6, TAKES_MORE = 1.5f, AT_ONCE = 120;
	/** How far energy is drawn from somebody, how often, and how much it takes from them and gives. */
	public static final double DRAWS = 12;
	public static final int DRAWS_EVERY = 10;
	public static final float DRAWN = 1.5f, GIVES = 9, GIVES_MORE = 3;
	/** Share of the gauges of another player that goes with it. */
	public static final float DRAINS = 0.04f;

	public static final double DASH = 2.4;
	public static final int DASHES = 9;
	public static final float RAM = 8;

	public static final int BURNS = 300, BURNS_LONGER = 200;

	public static final double NOVA = 8, DAWN = 9;
	public static final float STRIKES = 13, HEALS = 6, SHARES = 0.15f;

	/** The engine: seconds before it bursts, how close one has to be for its light to get in, how far it throws the others, and what it does to both. */
	public static final int SECONDS = 6;
	public static final double CLOSE = 4.5, THROWS = 11;
	public static final float BLOWS = 15, SCORCHES = 7;

	/** Ticks a sprint towards a far planet is held before one is there, what it takes, and how long until the next. */
	public static final int JUMPS = 30, JUMPS_AGAIN = 100;
	public static final float JUMP_COST = 50;

	/** How many times as fast as others one flies, and with a whole star inside. */
	public static final float FLIES = 1.6f, FLIES_BURNING = 2f;

	private CosmicRules() {
	}

	public static float against(float damage, boolean player) {
		return damage * (player ? PLAYERS : 1);
	}

	/** What a blow of energy turns into. @param rank of the deeper well */
	public static float absorbed(float damage, int rank) {
		return Math.min(AT_ONCE, damage * (TAKES + TAKES_MORE * rank));
	}

	public static float gives(int rank) {
		return GIVES + GIVES_MORE * rank;
	}

	public static boolean isStruck(double away) {
		return away <= CLOSE;
	}

	public static int hold(int held, boolean goes) {
		return goes ? held + 1 : 0;
	}

	public static boolean leaps(int held) {
		return held >= JUMPS;
	}

	public static double temper(boolean star, boolean dawn, boolean burning) {
		return (star ? 1.1 : dawn ? 0.85 : 1) * (burning ? 1.4 : 1);
	}

	public static int lasts(boolean longer) {
		return BURNS + (longer ? BURNS_LONGER : 0);
	}

	public static double nova(int rank) {
		return NOVA + 0.75 * rank;
	}

	public static double dawn(int rank) {
		return DAWN + 2 * rank;
	}

	public static float heals(int rank) {
		return HEALS + 1.5f * rank;
	}
}
