package com.mcumod.phases.phase1.ability;

/**
 * A weapon turning round the hand that holds it, as a function of time alone: it gathers speed, keeps it, then slows down and
 * always ends hanging straight down. Every game works it out by itself from the same start, so nothing is sent while it turns.
 *
 * @param speed how fast it already turned at the start, as a share of {@link #FASTEST}
 * @param angle where it was then, in degrees from hanging down
 * @param rises ticks during which it gathers speed or keeps it, {@link #HELD} until told otherwise
 */
public record SpinMotion(float speed, float angle, int rises) {

	public static final int HELD = Integer.MAX_VALUE;
	public static final SpinMotion REST = new SpinMotion(0f, 0f, 0);
	/** Ticks from rest to full speed. */
	public static final int FULL_AFTER = 40;
	/**
	 * Degrees a tick at full speed, a little over five turns a second. Not a quarter turn: seen once a tick, as in a film, the
	 * weapon would then stand still in four places.
	 */
	public static final float FASTEST = 97f;
	/** Ticks it takes to stop: from almost nothing, and what full speed adds. */
	private static final int STOPS = 10, STOPS_LATER = 12;

	/** The same movement carried on from there, for that many ticks. */
	public SpinMotion then(double age, int rises) {
		return new SpinMotion(speedAt(age), (float) (angleAt(age) % 360), rises);
	}

	/** Share of the full speed, from 0 to 1. */
	public float speedAt(double age) {
		if (age <= rises) return risen(Math.max(0, age));
		return (float) (risen(rises) * Math.max(0, 1 - (age - rises) / stops()));
	}

	/** Degrees turned since it hung straight down, whole turns included. */
	public double angleAt(double age) {
		if (age <= rises) return turned(Math.max(0, age));
		double from = turned(rises), length = stops(), share = Math.min(1, (age - rises) / length);
		double pace = risen(rises) * (double) FASTEST * length; // what it would cover without slowing down
		double way = Math.rint((from + pace / 2) / 360) * 360 - from;
		return from + pace * share * (1 - share) * (1 - share) + way * share * share * (3 - 2 * share);
	}

	public boolean isOver(double age) {
		return age > rises && age - rises >= stops();
	}

	/** Whether it comes to rest by itself from there. */
	public boolean isSlowing(double age) {
		return age > rises && !isOver(age);
	}

	private double stops() {
		return STOPS + STOPS_LATER * risen(rises);
	}

	private float risen(double age) {
		return (float) Math.min(1, speed + age / FULL_AFTER);
	}

	private double turned(double age) {
		double gathering = Math.min(age, (1 - speed) * (double) FULL_AFTER);
		return angle + FASTEST * (speed * gathering + gathering * gathering / (2 * FULL_AFTER) + (age - gathering));
	}
}
