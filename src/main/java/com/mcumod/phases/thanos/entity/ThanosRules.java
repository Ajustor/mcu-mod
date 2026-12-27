package com.mcumod.phases.thanos.entity;

import java.util.Arrays;

/** The numbers of Thanos. No game class in here. */
public final class ThanosRules {

	/** What he does, beside what every master of a place can do. The numbers only travel, they are not saved. */
	public static final int SWEEP = 70, WHIRL = 71, HURL = 72, POWER = 73, SPACE = 74, REALITY = 75, SOUL = 76, MOON = 77, SNAP = 78;

	public static final double HEALTH = 420, MORE = 0.6;
	/** Of his attacks, before what the difficulty makes of them. */
	public static final float SWEEPS = 8, WHIRLS = 6, HURLED = 7, WAVE = 7, STEP = 8, SOULS = 4, COLUMN = 5, ROCK = 9, CLOSES = 6;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int SWEEP_SIGN = 18, WHIRL_SIGN = 24, HURL_SIGN = 22, POWER_SIGN = 28, SPACE_SIGN = 26, REALITY_SIGN = 24, SOUL_SIGN = 24, MOON_SIGN = 40;
	public static final double SWEEP_REACH = 4.6, SWEEP_HALF = 75, WHIRL_REACH = 4.2, ROCK_WIDE = 2.6;
	/** His fingers snap after six seconds, unless his hand is struck hard enough: by one alone, whatever their weapon. */
	public static final int SNAP_LASTS = 120, SNAP_AGAIN = 900;
	public static final int SNAP_BLOWS = 3;
	public static final float SNAP_HURT = 24;
	/** Part of his health it gives him back. */
	public static final double HEALS = 0.25;
	/** How far from the middle he may stand, and how far a fight goes. The dial ends at 30. */
	public static final double STANDS = 26, ARENA = 34, ABOVE = 26;
	/** With nobody there for that long, he goes. */
	public static final int DESERTED = 600;

	private ThanosRules() {
	}

	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	/** 1, 2 or 3. He never goes back to an earlier one, even healed. */
	public static int phase(double health, double max, int before) {
		int now = health <= max / 3 ? 3 : health <= max * 2 / 3 ? 2 : 1;
		return Math.max(before, now);
	}

	public static int rest(int phase) {
		return phase == 1 ? 34 : phase == 2 ? 28 : 22;
	}

	/** Which attack comes next: never the same twice, none that cannot reach. @param high whether they are off the ground, or too far for his blade */
	public static int choose(int before, double away, boolean high, int phase, double roll) {
		int[] all = switch (phase) {
			case 1 -> new int[]{SWEEP, SWEEP, WHIRL, HURL, HURL};
			case 2 -> new int[]{SWEEP, HURL, POWER, SPACE, REALITY, SOUL};
			default -> new int[]{SWEEP, HURL, POWER, SPACE, MOON, MOON};
		};
		int[] fit = Arrays.stream(all).filter(a -> a != before && (a != SWEEP || away < SWEEP_REACH + 1.5 && !high) && (a != WHIRL || away < 9 && !high) && (a != POWER || !high)).toArray();
		// Far away or in the air there is always the blade that flies.
		return fit.length == 0 ? HURL : fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}

	public static boolean mayBegin(int phase, int sinceSnap) {
		return phase == 3 && sinceSnap >= SNAP_AGAIN;
	}

	/** Three blows whatever they are worth, or one that is worth a lot. */
	public static boolean isBroken(int blows, float hurt) {
		return blows >= SNAP_BLOWS || hurt >= SNAP_HURT;
	}

	/** Where somebody pushed or led too far belongs again, on the dial. */
	public static double[] keep(double x, double z) {
		double far = Math.hypot(x, z);
		return far <= STANDS ? new double[]{x, z} : new double[]{x / far * STANDS, z / far * STANDS};
	}

	/** Rocks of one fall: one for each of them, and some around. */
	public static int rocks(int players) {
		return Math.min(14, 5 + 2 * Math.max(1, players));
	}

	/** How long the hand shines before that power comes. */
	public static int sign(int action) {
		return switch (action) {
			case POWER -> POWER_SIGN;
			case SPACE -> SPACE_SIGN;
			case REALITY -> REALITY_SIGN * 3;
			case SOUL -> SOUL_SIGN;
			case MOON -> MOON_SIGN;
			case SNAP -> SNAP_LASTS;
			default -> 0;
		};
	}

	/** The colour of the stone each power comes from: the hand shines so before it, and one learns to read it. */
	public static int light(int action) {
		return switch (action) {
			case POWER -> 0xB65CFF;
			case SPACE -> 0x3FA4FF;
			case REALITY -> 0xFF3B36;
			case SOUL -> 0xFF9A2E;
			case SNAP -> 0xFFF3C4;
			case MOON -> 0xB65CFF;
			case SWEEP, WHIRL, HURL -> 0xE8B23C;
			default -> 0x3FA4FF;
		};
	}
}
