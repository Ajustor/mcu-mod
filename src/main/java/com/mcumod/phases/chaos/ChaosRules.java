package com.mcumod.phases.chaos;

/** The numbers of the path of Wanda, and what decides without looking at the world. No game class in here. */
public final class ChaosRules {

	/** What a player takes, of what anybody else would. */
	public static final float PLAYERS = 0.5f;

	public static final double BOLT_RANGE = 26, SPLASH = 1.8;
	public static final float BOLT = 6.5f, THROWN = 9f, OBJECT = 4f;

	/** How far one takes hold of something, where it hangs then, and for how many ticks. */
	public static final double REACH = 14, BEFORE = 3.6, THROW = 2.1;
	public static final int HOLDS = 100, HOLDS_PLAYER = 30;
	/** Ticks somebody thrown may fly before it no longer counts. */
	public static final int FLIES = 40;

	/** Mana for one blow on the shield, and for each half heart of it. */
	public static final float PER_BLOW = 6, PER_DAMAGE = 2.5f;
	public static final double SHARED = 4.5;

	public static final double DREAD_RANGE = 12, DREAD_ANGLE = 42;
	public static final int AFRAID = 140, TURNED = 140, BLURRED = 100;

	public static final double HEX = 7, AEGIS = 9;
	public static final float STORM = 10, HEALS = 6;
	public static final int WARDED = 240;

	/** How much chaos each of them stirs up in a Scarlet Witch, out of 100; and what it does once it gets away. */
	public static final float STIRS_BOLT = 7, STIRS_THROW = 12, STIRS_DREAD = 18, STIRS_STORM = 30;
	public static final double ESCAPES = 5.5;
	public static final float ESCAPE = 12, BACKLASH = 7;

	/** Holding the sceptre: ticks in all, between two pains, and how much each one hurts. Whoever begins it wounded does not live through it. */
	public static final int AWAKENS = 120, PAIN_EVERY = 20;
	public static final float PAIN = 2.5f;
	/** Blocks from the machine of a laboratory. */
	public static final double CALLS = 24;

	/** Gliding: how fast at most, how fast one sinks, by itself and crouching, and what it takes each tick, over what comes back. */
	public static final double PACE = 0.48, SINKS = 0.055, DIVES = 0.4;
	public static final float GLIDE_COST = 1.7f, GLIDE_START = 10;

	private ChaosRules() {
	}

	/** What her power is worth: more as chaos rises in a Scarlet Witch, less for whoever would rather protect. @param chaos from 0 to 1 */
	public static double temper(boolean scarlet, boolean warden, double chaos) {
		return scarlet ? 1.1 + 0.5 * Math.clamp(chaos, 0, 1) : warden ? 0.85 : 1;
	}

	public static float against(float damage, boolean player) {
		return damage * (player ? PLAYERS : 1);
	}

	public static int holds(int rank, boolean player) {
		return player ? HOLDS_PLAYER : HOLDS + 20 * rank;
	}

	public static double reach(int rank) {
		return REACH + 2 * rank;
	}

	public static float shieldCost(float damage) {
		return PER_BLOW + PER_DAMAGE * Math.min(damage, 40);
	}

	/** Every other one turns on the others, if there are others; whoever is alone can only run. */
	public static boolean turns(int which, int monsters) {
		return monsters > 1 && which % 2 == 0;
	}

	public static float storm(float base, int rank) {
		return base * (1 + 0.12f * rank);
	}

	public static double hex(int rank) {
		return HEX + 0.75 * rank;
	}

	public static double aegis(int rank) {
		return AEGIS + 2 * rank;
	}

	public static float heals(int rank) {
		return HEALS + 1.5f * rank;
	}

	/** Whether that tick of holding the sceptre hurts. @param held from 1 */
	public static boolean hurts(int held) {
		return held <= AWAKENS && held % PAIN_EVERY == 0;
	}

	/** What the air leaves of a speed in one tick, along the ground and downwards, and what weight adds: the game has them both pass before one is asked again. */
	private static final double AIR = 0.91, FALL = 0.98, WEIGHT = 0.08;

	/** One tick of gliding, from the speed the game left. @param wanted where the keys say, flat, at most of length one */
	public static double[] glide(double x, double y, double z, double wantedX, double wantedZ, boolean dives) {
		double sinks = dives ? DIVES : SINKS;
		x /= AIR;
		z /= AIR;
		y = y / FALL + WEIGHT;
		return new double[]{x + (wantedX * PACE - x) * 0.14, y > -sinks ? Math.max(-sinks, y - 0.05) : y + (-sinks - y) * 0.3, z + (wantedZ * PACE - z) * 0.14};
	}
}
