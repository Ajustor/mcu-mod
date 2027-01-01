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
	/** Whoever only falls is kept that far, and nobody gets nearer than {@link #NEAREST} while the land below is not ready. */
	private static final double KEPT = RADIUS + HEIGHT + 6, NEAREST = RADIUS + 20;
	/** Of a world without air: beyond the place where one changes worlds by more than the fastest ship needs to go on at full speed there. */
	private static final double NEAREST_OPEN = 220;
	/** Slower than that towards it, one is only passing by. */
	private static final double COMING = 0.1;
	/** What one goes down at, in blocks a tick, when one flies on where there is nothing but the planet to see. */
	private static final double SINKS = -2.4;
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

	/**
	 * The ground is flat, and its picture in space is the top of the planet. So whoever comes in from somewhere else is brought above the top on the way
	 * down: the planet turns under them, and has done so before the ground shows.
	 *
	 * @param side which way out from its middle one came in, of length 1
	 * @return the same at that altitude
	 */
	public static Point over(Point side, double y) {
		return over(side, y, EDGE);
	}

	/** @param in the altitude one came in at: below the edge when the server was slow to change their world, and nothing has turned yet there */
	public static Point over(Point side, double y, double in) {
		double all = turns(in);
		return towardsTop(side, all <= 0 ? 0 : Math.min(1, turns(y) / all));
	}

	private static double turns(double y) {
		double t = Math.clamp((y - HIDDEN) / (EDGE - HIDDEN), 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** @param left share of the way to the top that is still to go */
	public static Point towardsTop(Point side, double left) {
		double flat = Math.hypot(side.x, side.z), angle = Math.atan2(flat, side.y) * left;
		if (flat < 1e-9) return side.y > 0 ? new Point(0, 1, 0) : new Point(Math.sin(angle), Math.cos(angle), 0); // from the very bottom any way is good
		return new Point(side.x / flat * Math.sin(angle), Math.cos(angle), side.z / flat * Math.sin(angle));
	}

	/** How much of the ground is hidden, 0 to 1. */
	public static double hidden(double y) {
		double t = Math.clamp((y - HAZE) / (HIDDEN - HAZE), 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Near enough, and flying at it, from whatever side. The place is counted from its middle. */
	public static boolean enters(Point at, ShipFlight.Motion moved) {
		return at.length() < RADIUS + HEIGHT && nearing(at, moved) > COMING;
	}

	private static double nearing(Point at, ShipFlight.Motion now) {
		return -(now.x() * at.x + now.y() * at.y + now.z() * at.z) / at.length();
	}

	/** Over there the planet is below: the speed towards it becomes a speed down, and what goes along the ground goes on. */
	public static ShipFlight.Motion down(Point at, ShipFlight.Motion now) {
		double in = nearing(at, now), far = at.length();
		return new ShipFlight.Motion(now.x() + at.x / far * in, -in, now.z() + at.z / far * in);
	}

	/** For whoever flies on without climbing: where the planet hides the ground, level flight would lead nowhere. */
	public static ShipFlight.Motion sink(double y, ShipFlight.Motion now) {
		if (y <= HIDDEN || y > EDGE || now.y() <= SINKS) return now;
		return new ShipFlight.Motion(now.x(), now.y() + (SINKS - now.y()) * 0.2, now.z());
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

	/** Nobody flies into the planet: slower and slower, until the land over there is ready. */
	public static ShipFlight.Motion steer(Point at, ShipFlight.Motion now) {
		double far = at.length();
		if (far >= RADIUS + HEIGHT + 12) return level(at, now);
		return level(at, slowed(at, now, NEAREST));
	}

	/** The same before a world without air, whose picture one would fly through otherwise. */
	public static ShipFlight.Motion wait(Point at, ShipFlight.Motion now) {
		return slowed(at, now, NEAREST_OPEN);
	}

	private static ShipFlight.Motion slowed(Point at, ShipFlight.Motion now, double nearest) {
		double far = at.length(), over = nearing(at, now) - (far - nearest) * 0.05;
		return over <= 0 || far < 1e-9 ? now : new ShipFlight.Motion(now.x() + at.x / far * over, now.y() + at.y / far * over, now.z() + at.z / far * over);
	}
}
