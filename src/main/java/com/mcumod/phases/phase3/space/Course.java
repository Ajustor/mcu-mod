package com.mcumod.phases.phase3.space;

/** The way a pilot takes from one world to another, by themselves. Only numbers: no game here. */
public final class Course {

	/** So far from a planet one may jump, and turns round it until then. */
	private static final double CLEAR = 345, ROUND = 0.6;
	/** What lies before the bow is looked for that far. */
	private static final double SEES = 110, WIDE = 9;
	private static final double CLIMB = -60, AIMED = 6;
	/** Where the ground begins to show. */
	private static final double GROUND = 330;
	private static final double[][] ASIDE = {{0, 0}, {0, -18}, {0, 18}, {18, 0}, {-18, 0}, {0, -36}, {0, 36}, {36, 0}, {-36, 0}, {55, -20}, {-55, -20}, {0, -60}};

	/** Where to look to go that way, in degrees. */
	public record Helm(double yaw, double pitch) {
		private static Helm towards(double x, double y, double z) {
			return new Helm(Math.toDegrees(Math.atan2(-x, z)), -Math.toDegrees(Math.atan2(y, Math.hypot(x, z))));
		}

		private ShipFlight.Motion way() {
			double a = Math.toRadians(yaw), p = Math.toRadians(pitch);
			return new ShipFlight.Motion(-Math.sin(a) * Math.cos(p), -Math.sin(p), Math.cos(a) * Math.cos(p));
		}
	}

	private Course() {
	}

	/** Away from the one it comes from first, then straight to the other; round what is in the way. */
	public static Helm inSpace(Planet goal, double x, double y, double z) {
		Orbit.Point to = goal.from(x, y, z);
		double far = Math.max(1e-6, to.length()), wx = -to.x() / far, wy = -to.y() / far, wz = -to.z() / far;
		Planet near = Planet.nearest(x, y, z);
		Orbit.Point at = near.from(x, y, z);
		double away = at.length();
		if (near != goal && away < CLEAR) {
			double ox = at.x() / away, oy = at.y() / away, oz = at.z() / away, in = wx * ox + wy * oy + wz * oz;
			wx = (wx - ox * in) * ROUND + ox;
			wy = (wy - oy * in) * ROUND + oy;
			wz = (wz - oz * in) * ROUND + oz;
		}
		Helm straight = Helm.towards(wx, wy, wz), best = straight;
		double most = -1;
		for (double[] aside : ASIDE) {
			Helm one = new Helm(straight.yaw + aside[0], Math.clamp(straight.pitch + aside[1], -80, 80));
			double clear = AsteroidPlan.clear(x, y + 1.4, z, one.way(), WIDE, SEES);
			if (clear >= SEES) return one;
			if (clear <= most) continue;
			most = clear;
			best = one;
		}
		return best;
	}

	/** Out of the world of that planet. @param yaw where the bow points now */
	public static Helm out(Planet from, double x, double y, double z, double yaw) {
		if (from.hasAir()) return new Helm(yaw, CLIMB);
		return Helm.towards(x, Math.clamp(y - Planet.OPEN_DOWN - from.y, -20, 20), z);
	}

	/** Whether the bow points well enough for a jump, and it is worth one. @param since ticks since the last one */
	public static boolean jumps(Planet goal, double x, double y, double z, double yaw, int since) {
		Orbit.Point to = goal.from(x, y, z);
		if (since < 20 || to.length() < Space.NEAREST_JUMP || Planet.nearest(x, y, z).from(x, y, z).length() < CLEAR - 5) return false;
		return Math.abs(ShipFlight.wrap((float) (Math.toDegrees(Math.atan2(to.x(), -to.z())) - yaw))) < AIMED;
	}

	/** In the world it was to go to: whether the captain can have the helm back. */
	public static boolean isThere(Planet goal, double y) {
		return !goal.hasAir() || y < GROUND;
	}
}
