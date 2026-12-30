package com.mcumod.phases.hela.entity;

import java.util.Arrays;

/** The numbers of Hela and of Fenris. No game class in here. */
public final class HelaRules {

	public static final double HEALTH = 300, FENRIS = 170, MORE = 0.6;
	/** Of their attacks, before what the difficulty makes of them: at most half as much again. */
	public static final float SPIKE = 7, THROWN = 5, SWORD = 7, SLASH = 6, WALL = 5, BITE = 6, POUNCE = 7, RUN = 7;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int SPIKE_SIGN = 24, FAN_SIGN = 24, SWORD_SIGN = 20, SLASH_SIGN = 15, WALL_SIGN = 36, BITE_SIGN = 13, POUNCE_SIGN = 24, RUN_SIGN = 28, HOWL_SIGN = 30;
	/** From when the aim no longer changes: time to step aside. */
	public static final int FAN_SET = 9;
	/** How long the blades of a wall stand, and how long those of an attack do. */
	public static final int WALL_LASTS = 80, SPIKE_LASTS = 16;
	/** Half the opening of the fan, in degrees. */
	public static final double FAN = 34;
	public static final double SLASHES = 3.6, SPIKES = 1.15;
	/** Half the width of the nave, between its columns: how far a wall goes. */
	public static final double NAVE = 11.5;
	/** Half the way left open in a wall, in blocks. */
	public static final double GAP = 1.9;
	private static final double APART = 1.35;
	/** How long she keeps a weapon thrown at her, and how long before she catches another. */
	public static final int HOLDS = 70, CATCHES_AGAIN = 220;
	/** How long the lightning of an Asgardian stays awake, and how long before it can wake again. */
	public static final int STORM = 360, CALM = 700;
	public static final double WAKES = 12;

	/** Whoever is that far over the wolf is out of the reach of his teeth and of his run. */
	public static final double ALOFT = 4;

	private HelaRules() {
	}

	/** Every player more makes them tougher, by a little less than one player's worth. */
	public static double health(double alone, int players) {
		return alone * (1 + MORE * Math.max(0, players - 1));
	}

	public static int rest(boolean second) {
		return second ? 20 : 34;
	}

	public static int blades(boolean second) {
		return second ? 7 : 5;
	}

	/** Which way each blade of a fan goes, in degrees from the middle. */
	public static double[] fan(int count, double half) {
		double[] out = new double[count];
		for (int i = 0; i < count; i++) out[i] = count == 1 ? 0 : half * (2.0 * i / (count - 1) - 1);
		return out;
	}

	/** Where the blades of a wall stand across the room, but for the way through. @param gap middle of that way */
	public static double[] wall(double gap) {
		int most = (int) Math.floor(2 * NAVE / APART);
		return java.util.stream.IntStream.rangeClosed(0, most).mapToDouble(i -> -NAVE + i * 2 * NAVE / most).filter(x -> Math.abs(x - gap) > GAP).toArray();
	}

	/** The ways through three walls in a row: never the same twice, never out of the room, and near enough to be run to. */
	public static double[] gaps(double first, double roll, double other) {
		double most = NAVE - GAP - 1;
		double one = Math.clamp(first + (roll < 0.5 ? -3.5 : 3.5), -most, most);
		double step = 4 + 2.5 * other;
		double two = one + step > most ? one - step : one - step < -most ? one + step : roll < 0.5 ? one + step : one - step;
		double three = two + step > most ? two - step : two - step < -most ? two + step : other < 0.5 ? two + step : two - step;
		return new double[]{one, two, three};
	}

	/** Which attack comes next: never the same twice, none that cannot reach, walls only once her antlers are out. */
	public static int choose(int before, double away, boolean second, boolean walled, double roll) {
		int[] all = {Hela.SPIKES, Hela.SPIKES, Hela.FAN, Hela.FAN, Hela.WIND_UP, Hela.SLASH, Hela.WALLS, Hela.WALLS};
		int[] fit = Arrays.stream(all).filter(a -> a != before && (a != Hela.SLASH || away < SLASHES + 0.4) && (a != Hela.WIND_UP || away > 3 && away < 11)
				&& (a != Hela.WALLS || second && !walled && away > 3) && (a != Hela.FAN || away > 2.5)).toArray();
		return fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}

	/** The same for Fenris. @param company of the dead around him */
	public static int prowl(int before, double away, double over, int company, double roll) {
		// Only his leap goes up there, and it goes as far as he sees them.
		if (over > ALOFT) return before != Fenris.HOWL && company < 2 && roll > 0.7 ? Fenris.HOWL : Fenris.POUNCE;
		int[] all = {Fenris.BITE, Fenris.BITE, Fenris.POUNCE, Fenris.RUN, Fenris.HOWL};
		int[] fit = Arrays.stream(all).filter(a -> a != before && (a != Fenris.BITE || away < 4.5) && (a != Fenris.POUNCE || away > 4 && away < 15) && (a != Fenris.RUN || away > 5) && (a != Fenris.HOWL || company < 2)).toArray();
		return fit.length == 0 ? away < 4.5 ? Fenris.BITE : Fenris.RUN : fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}
}
