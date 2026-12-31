package com.mcumod.phases.phase3.svartalfheim;

import com.mcumod.phases.phase3.entity.Barrel;
import java.util.Arrays;

/** The numbers of Malekith, of his soldiers and of their ship. No game class that needs a world in here. */
public final class MalekithRules {

	/** What he does, beside what every master of a place can do. The numbers only travel, they are not saved. */
	public static final int CUTS = 110, SINGULARITY = 111, WAVES = 112, LANCES = 113, BLINK = 114, UPHEAVAL = 115;

	/** Between Hela, who has 300, and Thanos, who has 420. */
	public static final double HEALTH = 360, MORE = 0.6, ARMOUR = 9;
	/** Part of his health at which he takes the Aether. */
	public static final double DRAWS = 0.6;
	/** And at which others come to help him. */
	private static final double CALLS = 0.4;
	/** Of his attacks, before what the difficulty makes of them. */
	public static final float CUT = 5, CORE = 2, COLLAPSE = 5, WAVE = 7, LANCE = 8;
	/** Ticks between the first sign of an attack and its first blow. */
	public static final int CUT_SIGN = 14, SINGULARITY_SIGN = 20, WAVE_SIGN = 26, LANCE_SIGN = 24, BLINK_SIGN = 22, UPHEAVAL_SIGN = 44;
	/** From when his aim no longer changes: time to step aside. */
	public static final int CUT_SET = 6;
	/** From one of his quick strikes to the next. */
	public static final int CUT_AGAIN = 13;
	public static final double CUT_REACH = 3.2, CUT_HALF = 65, DASH = 9;

	/** Of the dark singularity: how far it pulls, for how long, how near one is hurt and how near its end hurts. */
	public static final double PULLS = 5.5, CORE_WIDE = 1.3, COLLAPSES = 2.4;
	public static final int SINGULARITY_LASTS = 50, CORE_EVERY = 10;

	/** Of the waves: blocks a tick, how far, how high one has to be. */
	public static final double WAVE_SPEED = 0.7, WAVE_FAR = 20, WAVE_HIGH = 0.7, WAVE_THICK = 0.8;
	public static final int WAVE_APART = 18;

	/** Of a lance: half its width, how high it goes, how long it stands. */
	public static final double LANCE_WIDE = 1.2, LANCE_HIGH = 7;
	public static final int LANCE_LASTS = 14, LANCE_SINKS = 8;

	/** After the greatest of his blows he is open; it only comes back so many ticks later. */
	public static final int OPEN = 60, UPHEAVAL_AGAIN = 560;

	/** How far from the middle of the field he may stand, how far a fight goes, and how high over it. */
	public static final double STANDS = 21, ARENA = 33, ABOVE = 26, BELOW = -8;

	/** Nobody left to fight for that long: he gets back, little by little, what they took from him. */
	public static final int IDLE = 600;
	private static final double HEALS = 0.01;

	// ------------------------------------------------------------------------------------------------ his soldiers

	public static final double ELF_HEALTH = 24, ELF_ARMOUR = 4;
	public static final float BLADE = 4, SHOT = 3, BUTT = 2;
	public static final int AIM_SIGN = 24, AIM_REST = 50;
	public static final double AIM_RANGE = 24;
	/** Of their rifles, as the model has it. */
	public static final Barrel BARREL = new Barrel(14.4f, 3.2f, 1f);

	private MalekithRules() {
	}

	/** Every player more makes him tougher, by a little less than one player's worth. */
	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	/** Whether the time has come to take it. Never twice in a fight, even healed. */
	public static boolean draws(boolean has, double health, double most) {
		return !has && health <= most * DRAWS;
	}

	/** Whether his ship is called again, once and not as soon as he has the Aether. */
	public static boolean calls(double health, double most) {
		return health <= most * CALLS;
	}

	public static int rest(boolean aether) {
		return aether ? 18 : 36;
	}

	public static int cuts(boolean aether) {
		return aether ? 3 : 2;
	}

	/** How long a whole row of quick strikes takes. */
	public static int cutting(boolean aether) {
		return CUT_SIGN + CUT_AGAIN * (cuts(aether) - 1) + 12;
	}

	/**
	 * Which attack comes next: never the same twice, none that cannot reach.
	 *
	 * @param high  whether they are off the ground
	 * @param since ticks since the greatest of them
	 */
	public static int choose(int before, double away, boolean high, boolean aether, int since, double roll) {
		if (aether && since >= UPHEAVAL_AGAIN) return UPHEAVAL;
		int[] all = aether ? new int[]{CUTS, CUTS, WAVES, WAVES, LANCES, LANCES, SINGULARITY, BLINK} : new int[]{CUTS, CUTS, CUTS, SINGULARITY};
		int[] fit = Arrays.stream(all).filter(a -> a != before && (a != CUTS || away < DASH && !high) && (a != WAVES || !high) && (a != BLINK || away > 5)).toArray();
		// Far away or in the air there is always what he throws.
		return fit.length == 0 ? aether && before != LANCES ? LANCES : SINGULARITY : fit[Math.min(fit.length - 1, (int) (roll * fit.length))];
	}

	/** What the singularity adds to somebody's speed in a tick, towards its middle: less than it takes to walk away from it, wherever they are in it. */
	public static double pull(double away, boolean ground) {
		if (away >= PULLS || away < 0.2) return 0;
		double near = 1 - away / PULLS;
		// In the air nothing holds them back: a little is a lot.
		return (0.03 + 0.045 * near) * (ground ? 1 : 0.2);
	}

	/** How far the first of the waves is, that long after it left him; less than nothing before, or once it is gone. */
	public static double wave(double since) {
		double far = 1.2 + since * WAVE_SPEED;
		return since < 0 || far > WAVE_FAR ? -1 : far;
	}

	/** How long after the first one the last of them has gone. */
	public static int rolling(int waves) {
		return (int) Math.ceil((WAVE_FAR - 1.2) / WAVE_SPEED) + WAVE_APART * (waves - 1);
	}

	/** Out of the ground, from 0 to 1, {@code t} ticks after it came. */
	public static float lance(float t) {
		if (t <= 0) return 0;
		float out = Math.min(1f, t / 2.5f), back = Math.clamp((t - LANCE_LASTS) / LANCE_SINKS, 0f, 1f);
		return out * (1 - back * back);
	}

	/** Where the lances of his greatest blow stand around him: rings with a way through each, never two in a line. x, z. */
	public static double[][] rings(double turn) {
		double[][] out = new double[RINGS[0] + RINGS[1]][];
		int at = 0;
		for (int ring = 0; ring < 2; ring++) for (int i = 0; i < RINGS[ring]; i++) {
			double angle = turn + Math.PI * 2 * (i + 0.5 * ring) / RINGS[ring], far = ring == 0 ? 5.5 : 11;
			out[at++] = new double[]{Math.sin(angle) * far, Math.cos(angle) * far};
		}
		return out;
	}

	private static final int[] RINGS = {5, 9};

	/** Where somebody pushed or led too far belongs again, on the field. */
	public static double[] keep(double x, double z) {
		double far = Math.hypot(x, z);
		return far <= STANDS ? new double[]{x, z} : new double[]{x / far * STANDS, z / far * STANDS};
	}

	/** What he gets back in a second when nobody has been there for a while: never what would give the Aether back. */
	public static float heals(int idle, boolean aether, double health, double most) {
		if (idle < IDLE) return 0;
		return (float) Math.clamp((aether ? DRAWS : 1) * most - health, 0, most * HEALS);
	}

	/** Those who come down with him: as many rifles as blades. */
	public static int escort(int players) {
		return Math.min(8, 3 + Math.max(1, players));
	}

	/** Those who come once, when he has the Aether. */
	public static int help(int players) {
		return Math.min(6, 1 + Math.max(1, players));
	}

	// ------------------------------------------------------------------------------------------------ their ship

	/** Ticks it takes to come, and to go; how long its light stays before the first of them comes down. */
	public static final int FLIES = 170, GOES = 170, WAITS = 14;
	/** Over the field: its middle, and what they come down from. */
	public static final double HOVERS = 25, BELLY = 19.5;
	/** Blocks a tick, down or up in its light. */
	public static final double LIFT = 0.2;
	private static final double FAR = 290;

	/** Where it is from its place over the field, and which way it is turned: x, y, z, and degrees from the east towards the south. @param left ticks before it is there */
	public static double[] coming(double left) {
		double s = Math.clamp(left / FLIES, 0, 1);
		return new double[]{-FAR * s * s, 38 * s * s, 0, 0};
	}

	/** The same once it leaves: away over the road, not back. */
	public static double[] going(double since) {
		double s = Math.clamp(since / GOES, 0, 1), x = FAR * s * s, z = 0.55 * FAR * s * s * s;
		return new double[]{x, 40 * s * s, z, Math.toDegrees(Math.atan(0.55 * 1.5 * s))};
	}
}
