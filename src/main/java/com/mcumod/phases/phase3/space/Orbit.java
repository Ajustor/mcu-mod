package com.mcumod.phases.phase3.space;

/**
 * Where the Earth and space meet: plain numbers, no game class. Space is another world, so both sides are seen from one same
 * place, counted from the middle of the planet: at {@link #EDGE} blocks up, the view is the same in either.
 */
public final class Orbit {

	/** The Earth in space, and the height of the ship above its ground where the worlds meet. */
	public static final double RADIUS = 150, HEIGHT = 60;
	/** How high the middle of every planet is, in blocks of space. */
	public static final double MIDDLE_Y = -146;
	/** Seen from the overworld: from here up the planet falls away, until the ship changes world. */
	public static final double LEAVING = 420, EDGE = 700;
	/** From here up the ground is hidden little by little by the planet as seen from above. */
	public static final double HAZE = 340, HIDDEN = 440;
	private static final double LOWEST = 0.5, POWER = (EDGE - LEAVING) / (HEIGHT - LOWEST);
	/** Coming back is only possible over this share of the planet, the ship is led there. */
	private static final double ENTRY = RADIUS + 20;
	/** From here up nobody is led anywhere; below, whoever comes in from the side is kept that far. */
	private static final double LED = ENTRY + 8, KEPT = RADIUS + HEIGHT + 6;
	/** How far up and down one may fly in space. */
	private static final double TOP = 230, BOTTOM = -170;

	public record Point(double x, double y, double z) {
		public double length() {
			return Math.sqrt(x * x + y * y + z * z);
		}
	}

	private Orbit() {
	}

	/** Height above the planet at that altitude of the overworld. At the edge a block up is a block up on both sides. */
	public static double height(double y) {
		if (y >= EDGE) return HEIGHT + y - EDGE;
		return LOWEST + (HEIGHT - LOWEST) * Math.pow(Math.max(0, y - LEAVING) / (EDGE - LEAVING), POWER);
	}

	public static double altitude(double height) {
		if (height >= HEIGHT) return EDGE + height - HEIGHT;
		return LEAVING + (EDGE - LEAVING) * Math.pow(Math.max(0, height - LOWEST) / (HEIGHT - LOWEST), 1 / POWER);
	}

	/** Coming in beside the pole, one is brought above it on the way down: how much is left of the way to the side. */
	public static double aside(double height) {
		return Math.clamp(height / HEIGHT, 0, 1);
	}

	/** How much of the ground is hidden, 0 to 1. */
	public static double hidden(double y) {
		double t = Math.clamp((y - HAZE) / (HIDDEN - HAZE), 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** On its way down over the top of the planet, or over its shoulder, where one is kept a little further. The place is counted from its middle. */
	public static boolean enters(Point at, double up) {
		return up < 0 && at.y > ENTRY && at.length() < (at.y > LED ? RADIUS + HEIGHT : KEPT + 2);
	}

	/** There is a top and a bottom to space. */
	private static ShipFlight.Motion level(Point at, ShipFlight.Motion now) {
		double world = at.y + MIDDLE_Y, y = now.y();
		if (world > TOP) y = Math.min(y, (TOP - world) * 0.05);
		if (world < BOTTOM) y = Math.max(y, (BOTTOM - world) * 0.05);
		return new ShipFlight.Motion(now.x(), y, now.z());
	}

	/** Whoever would only fall is kept off, wherever they come from. */
	public static ShipFlight.Motion aloft(Point at, ShipFlight.Motion now) {
		double far = at.length();
		if (far >= RADIUS + HEIGHT + 12) return level(at, now);
		double ox = at.x / far, oy = at.y / far, oz = at.z / far, in = now.x() * ox + now.y() * oy + now.z() * oz;
		double out = Math.max(in, (KEPT - far) * 0.05) - in;
		return level(at, new ShipFlight.Motion(now.x() + ox * out, now.y() + oy * out, now.z() + oz * out));
	}

	/** Nobody flies into the planet: from the side or from below, the ship is led around, to where one can go down. */
	public static ShipFlight.Motion steer(Point at, ShipFlight.Motion now) {
		double x = now.x(), y = now.y(), z = now.z(), far = at.length();
		if (far < RADIUS + HEIGHT + 12 && at.y <= LED || far < RADIUS + 15) {
			double ox = at.x / far, oy = at.y / far, oz = at.z / far, in = x * ox + y * oy + z * oz;
			// Never closer, and out again if it is too close.
			double out = Math.max(in, (KEPT - far) * 0.05) - in;
			x += ox * out;
			y += oy * out;
			z += oz * out;
			double flat = Math.hypot(at.x, at.z), pull = 1.2;
			// Along the ground towards the pole; right under the planet any way is good.
			double tx = flat < 1e-3 ? 1 : -at.x / flat * oy, ty = flat / far, tz = flat < 1e-3 ? 0 : -at.z / flat * oy;
			double along = x * tx + y * ty + z * tz;
			if (along < pull) {
				x += tx * (pull - along) * 0.2;
				y += ty * (pull - along) * 0.2;
				z += tz * (pull - along) * 0.2;
			}
		}
		return level(at, new ShipFlight.Motion(x, y, z));
	}
}
