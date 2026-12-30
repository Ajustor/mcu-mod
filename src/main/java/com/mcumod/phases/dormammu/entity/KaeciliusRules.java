package com.mcumod.phases.dormammu.entity;

/** The numbers of Kaecilius. No game class in here. */
public final class KaeciliusRules {

	public static final double HEALTH = 240, MORE = 0.6;
	/** Of his attacks, before what the difficulty makes of them: at most half as much again. */
	public static final float BLADE = 7, FOLD = 6, RUSH = 8;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int BLADES_SIGN = 30, FOLD_SIGN = 26, RUSH_SIGN = 24, CALL_SIGN = 34;
	/** Of one row: how many, the first one's distance and the step, how high, how long the row is there once it began. */
	public static final int BLADES = 12, ROW_LASTS = 26;
	private static final double FIRST = 1.4, STEP = 1.15;
	public static final double BLADE_HIGH = 2.4;
	/** The fold: blocks it runs, and half its width; what one has to be above. */
	public static final double FOLD_REACH = 17, FOLD_WIDE = 2.6, FOLD_THICK = 0.75, FOLD_CLEARS = 0.6;
	private static final double FOLD_SPEED = 0.52;
	/** Whoever is that far over him is out of the reach of his blades, of the ground and of his rush. */
	public static final double ALOFT = 4;
	/** Of his own around him before he calls more. */
	public static final int COMPANY = 2;

	private KaeciliusRules() {
	}

	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	public static int rest(boolean second) {
		return second ? 20 : 34;
	}

	/** Rows he draws at once. */
	public static int rows(boolean second) {
		return second ? 5 : 3;
	}

	/** Degrees from the middle one. */
	public static float fan(int row, boolean second) {
		int half = rows(second) / 2;
		return (row - half) * (second ? 26 : 22);
	}

	/** Tick after the sign at which that blade comes out. */
	public static int risesAt(int blade) {
		return 1 + blade * 9 / 10;
	}

	public static double bladeAway(int blade) {
		return FIRST + blade * STEP;
	}

	/** How far out a blade is at that time since the sign, from 0 to 1 and back. */
	public static float out(int blade, double since) {
		double t = since - risesAt(blade) + 1;
		return (float) (t <= 0 ? 0 : t < 3 ? t / 3 : t < 9 ? 1 : Math.max(0, 1 - (t - 9) / 5));
	}

	/** How far the crest is at that age of it; negative while the ground only trembles. */
	public static double foldAt(double age) {
		return (age - FOLD_SIGN) * FOLD_SPEED;
	}

	public static int calls(int players) {
		return Math.min(4, 1 + Math.max(1, players));
	}

	/** Which attack comes next: never the same twice, none that cannot reach, and no crowd. At whoever flies he throws what his own throw. */
	public static int choose(int before, double away, double over, boolean second, int company, double roll) {
		if (over > ALOFT) return second && company < COMPANY && before != Kaecilius.CALL && roll < 0.5 ? Kaecilius.CALL : Kaecilius.THROW;
		int[] all = {Kaecilius.BLADES, Kaecilius.FOLD, Kaecilius.WIND_UP, Kaecilius.CALL};
		int[] fit = java.util.Arrays.stream(all).filter(a -> a != before && (a != Kaecilius.WIND_UP || away > 2.5 && away < 11 && before != Kaecilius.LUNGE)
				&& (a != Kaecilius.CALL || second && company < COMPANY)).toArray();
		return fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}
}
