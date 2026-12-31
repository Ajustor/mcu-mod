package com.mcumod.phases.skull;

/** The numbers of a super-soldier of the flawed serum, and what decides without looking at the world. No game class in here. */
public final class SkullPathRules {

	/** What a player takes, of what anybody else would. */
	public static final float PLAYERS = 0.5f;

	/** One bolt of a volley, ticks between two of them, and how fast they go. */
	public static final float BOLT = 4.5f;
	public static final int APART = 3;
	public static final double SPEED = 2.2;

	/** Of the charge, his pistol in hand or not. */
	public static final float SURGE = 7, SURGE_UNARMED = 4;

	/** Marks on the ground: how far, how wide, ticks before they burst, and what that does. */
	public static final double MARKS_RANGE = 24, MARK = 2.4, MARKS_APART = 2.6;
	public static final int MARKS = 3, SIGN = 24;
	public static final float BURST = 9;

	/** The ray: how far, what it does each time and how often, ticks it takes to come and those it lasts, degrees it turns each tick. */
	public static final double BEAM_RANGE = 24, BEAM_WIDTH = 0.25, BEAM_TURN = 2.2;
	public static final float BEAM = 2.2f;
	public static final int BEAM_EVERY = 4, BEAM_COMES = 10, BEAM_LASTS = 60;

	/** What is left of fire, lightning, explosions and shots of energy for whoever has been burnt by worse. */
	public static final float BURNT = 0.7f;

	/** How far a commander is heard, what those who hear him add to their blows, and what they add while he gives an order. */
	public static final double HEARD = 12, ORDER_RANGE = 32;
	public static final float LED = 0.1f, ORDERED = 0.2f;
	public static final int ORDER = 120;
	/** Stamina for each of the group when somebody falls under an order. */
	public static final float SPOILS = 15;

	/** A living weapon: blows that count at most, what each adds, and ticks between two that count. */
	public static final int CHARGES = 5, GAP = 6;
	public static final float CHARGED = 0.04f;

	private SkullPathRules() {
	}

	/** @param rank in keeping a steady hand */
	public static int bolts(int rank) {
		return rank >= 3 ? 4 : 3;
	}

	/** Degrees a bolt may go astray, either way. */
	public static float spread(int rank) {
		return 2.4f - 0.7f * rank;
	}

	public static float against(float damage, boolean player) {
		return player ? damage * PLAYERS : damage;
	}

	/** @param rank in being heard */
	public static double heard(int rank) {
		return HEARD + 2 * rank;
	}

	public static int order(int rank) {
		return ORDER + 20 * rank;
	}

	/** What one commander adds to the blows of those around him. */
	public static float lead(boolean ordering) {
		return ordering ? ORDERED : LED;
	}

	/** Several commanders are not worth more than the best of them. */
	public static float best(float... leads) {
		float best = 0;
		for (float lead : leads) best = Math.max(best, lead);
		return best;
	}

	/** What is held in a living weapon. */
	public record Charge(int count, long last) {

		public static final Charge NONE = new Charge(0, Long.MIN_VALUE / 2);

		/** One more blow, unless it is the same one still: a ray strikes many times. */
		public Charge struck(long now) {
			return now - last < GAP ? this : new Charge(Math.min(CHARGES, count + 1), now);
		}

		/** After it was let out: some of it stays in whoever has learnt to keep it. */
		public Charge spent(int kept) {
			return new Charge(Math.min(count, kept), last);
		}

		public boolean isFull() {
			return count >= CHARGES;
		}
	}

	public static float charged(int count) {
		return 1 + CHARGED * count;
	}

	public static double overflow(int count) {
		return 3 + 0.6 * count;
	}

	public static float overflowDamage(int count) {
		return 4 + 2.4f * count;
	}

	/**
	 * From one way of looking towards another, by so many degrees at most.
	 *
	 * @param from both of length one: x, y, z
	 */
	public static double[] turn(double[] from, double[] to, double degrees) {
		double dot = Math.clamp(from[0] * to[0] + from[1] * to[1] + from[2] * to[2], -1, 1), angle = Math.acos(dot), most = Math.toRadians(degrees);
		if (angle <= most) return to.clone();
		// What of the other way is across this one. Straight behind there is none: then by the side.
		double[] side = {to[0] - from[0] * dot, to[1] - from[1] * dot, to[2] - from[2] * dot};
		double length = Math.sqrt(side[0] * side[0] + side[1] * side[1] + side[2] * side[2]);
		if (length < 1.0e-6) {
			side = new double[]{-from[2], 0, from[0]};
			length = Math.hypot(side[0], side[2]);
			if (length < 1.0e-6) {
				side = new double[]{1, 0, 0};
				length = 1;
			}
		}
		double cos = Math.cos(most), sin = Math.sin(most) / length;
		return new double[]{from[0] * cos + side[0] * sin, from[1] * cos + side[1] * sin, from[2] * cos + side[2] * sin};
	}
}
