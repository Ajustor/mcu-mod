package com.mcumod.phases.phase3.space;

/** How the Benatar flies: plain numbers, no game class. Speeds in blocks per tick, angles in degrees. */
public final class ShipFlight {

	public static final double CRUISE = 1.8, SPACE_CRUISE = 3.2, REVERSE = 0.35, STRAFE = 0.45, LIFT = 0.5;
	/** How many times as fast with a better engine. */
	public static final double ENGINE = 1.35;
	/** Share of the way to the asked speed covered each tick: slow to get going, quicker to stop. */
	private static final double THRUST = 0.045, BRAKE = 0.1, GRIP = 0.16;
	/** Share of what is left before land that has yet to come that it may cover in one tick: it stops short of it without a jolt. */
	private static final double WARY = 0.15;
	private static final float TURN = 6f, LAG = 0.16f, MAX_PITCH = 68f;
	/** Without a pilot it settles down gently; a wreck falls. */
	private static final double SETTLE = -0.28, FALL = -1.6;

	public record Motion(double x, double y, double z) {
		public double length() {
			return Math.sqrt(x * x + y * y + z * z);
		}
	}

	private ShipFlight() {
	}

	/** The bow follows the eyes of the pilot, no faster than the ship can turn. */
	public static float turn(float yaw, float wanted) {
		return yaw + Math.clamp(wrap(wanted - yaw) * LAG, -TURN, TURN);
	}

	/** It only noses up or down when it moves. */
	public static float pitch(float pitch, float wanted, double speed) {
		float goal = Math.clamp(wanted, -MAX_PITCH, MAX_PITCH) * (float) Math.min(1, speed / (CRUISE * 0.5));
		return pitch + (goal - pitch) * LAG;
	}

	/**
	 * @param yaw     where the bow points
	 * @param pitch   where the pilot looks, positive down
	 * @param forward 1, 0 or -1
	 * @param left    1, 0 or -1
	 */
	public static Motion fly(Motion now, float yaw, float pitch, float forward, float left, boolean up, boolean grounded, boolean space) {
		return fly(now, yaw, pitch, forward, left, up, grounded, space, 1);
	}

	/** @param engine how many times as fast as any other */
	public static Motion fly(Motion now, float yaw, float pitch, float forward, float left, boolean up, boolean grounded, boolean space, double engine) {
		double a = Math.toRadians(yaw), p = Math.toRadians(pitch);
		double along = forward > 0 ? cruise(space) * engine : forward < 0 ? -REVERSE : 0, side = Math.signum(left) * STRAFE;
		double x = -Math.sin(a) * Math.cos(p) * along + Math.cos(a) * side;
		double y = -Math.sin(p) * along + (up ? LIFT : 0);
		double z = Math.cos(a) * Math.cos(p) * along + Math.sin(a) * side;
		// Off the ground first, whatever the pilot looks at.
		if (grounded && forward != 0) y = Math.max(y, 0.3);
		// What goes sideways is held back harder than it speeds up: in a turn it follows its bow instead of sliding.
		double ahead = now.z * Math.cos(a) - now.x * Math.sin(a), aside = now.x * Math.cos(a) + now.z * Math.sin(a);
		double wanted = z * Math.cos(a) - x * Math.sin(a);
		ahead += (wanted - ahead) * (forward > 0 ? THRUST : BRAKE);
		aside += (side - aside) * GRIP;
		return new Motion(-Math.sin(a) * ahead + Math.cos(a) * aside, now.y + (y - now.y) * (up || along == 0 ? BRAKE : THRUST * 1.5), Math.cos(a) * ahead + Math.sin(a) * aside);
	}

	public static double cruise(boolean space) {
		return space ? SPACE_CRUISE : CRUISE;
	}

	/** From how far away, in blocks, land that is missing slows it down at that speed. */
	public static double brakesFrom(double speed) {
		return speed / WARY;
	}

	/** @param clear blocks left that way before land that has yet to come */
	public static Motion wary(Motion now, double clear) {
		double speed = now.length(), most = clear * WARY;
		return speed <= most ? now : new Motion(now.x * most / speed, now.y * most / speed, now.z * most / speed);
	}

	/** Nobody at the controls, in space: it stops where it is. */
	public static Motion hover(Motion now) {
		return new Motion(now.x * 0.95, now.y * 0.95, now.z * 0.95);
	}

	/** Nobody at the controls. */
	public static Motion drift(Motion now, boolean wreck, boolean grounded, boolean afloat) {
		double y = grounded ? -0.04 : wreck ? Math.max(FALL, now.y - 0.08) : now.y + (SETTLE - now.y) * BRAKE;
		if (afloat && !wreck) y = 0.06;
		return new Motion(now.x * (grounded ? 0.6 : 0.92), y, now.z * (grounded ? 0.6 : 0.92));
	}

	public static float wrap(float degrees) {
		float d = degrees % 360f;
		return d >= 180f ? d - 360f : d < -180f ? d + 360f : d;
	}
}
