package com.mcumod.assistant.travel;

/** Flies over the land: climbs before a mountain rather than at its foot, and comes down gently behind it. No Minecraft here. */
public final class Cruise {

	/** The highest block at that place, {@link #UNKNOWN} where the land is not there yet. */
	public interface Land {
		double top(double x, double z);
	}

	public static final double UNKNOWN = Double.NaN;
	/** Blocks above the ground, and how far ahead it is looked at. */
	public static final double ABOVE = 14, AHEAD = 112;
	/** Before a slope, one has to be up already. */
	private static final double EARLY = 12;
	private static final double STEP = 4, ASIDE = 3;
	/** Of the way flown, down. */
	private static final double GLIDE = 0.35;
	/** Without any land in sight, this far has to be known for full speed. */
	private static final double SIGHT = 48;

	/** @param dx level part of the way, for one tick, and so on */
	public record Move(double dx, double dy, double dz) {
	}

	private Cruise() {
	}

	/**
	 * @param pace blocks a tick at the most, however one goes
	 * @param roof nothing above that
	 */
	public static Move next(Land land, double x, double y, double z, double toX, double toZ, double pace, double roof) {
		double wayX = toX - x, wayZ = toZ - z, left = Math.hypot(wayX, wayZ);
		if (left < 1e-6) return new Move(0, 0, 0);
		wayX /= left;
		wayZ /= left;
		double slope = Double.NEGATIVE_INFINITY, highest = Double.NEGATIVE_INFINITY, known = AHEAD;
		for (double far = 0; far <= Math.min(AHEAD, left); far += STEP) {
			double top = Double.NEGATIVE_INFINITY;
			boolean seen = true;
			for (int side = -1; side <= 1; side++) {
				double at = land.top(x + wayX * far - wayZ * side * ASIDE, z + wayZ * far + wayX * side * ASIDE);
				if (Double.isNaN(at)) seen = false;
				else top = Math.max(top, at);
			}
			if (!seen) {
				known = far;
				break;
			}
			double wanted = Math.min(roof, top + ABOVE);
			highest = Math.max(highest, wanted);
			slope = Math.max(slope, (wanted - y) / Math.max(1, far - EARLY));
		}
		double level = pace * Math.clamp(known / SIGHT, 0, 1);
		if (highest == Double.NEGATIVE_INFINITY) return new Move(0, 0, 0); // nothing is known: it is waited for
		if (slope <= 0) {
			double down = Math.max(-GLIDE * level, highest - y);
			return share(wayX, wayZ, Math.min(level, left), Math.min(0, down), pace);
		}
		// Too steep to be flown at that speed: slower ahead, all of it up.
		return share(wayX, wayZ, Math.min(level, left), Math.min(slope * Math.max(level, 0.3), roof - y), pace);
	}

	private static Move share(double wayX, double wayZ, double level, double up, double pace) {
		up = Math.clamp(up, -pace, pace);
		level = Math.min(level, Math.sqrt(Math.max(0, pace * pace - up * up)));
		return new Move(wayX * level, up, wayZ * level);
	}
}
