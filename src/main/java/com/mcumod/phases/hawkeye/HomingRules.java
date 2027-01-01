package com.mcumod.phases.hawkeye;

import net.minecraft.world.phys.Vec3;

/** How an arrow of Hawkeye turns towards the one it was let go for. Nothing but numbers. */
public final class HomingRules {

	/** Blocks a tick, straight ahead; degrees a tick it may turn, towards a creature and towards a player, who must be able to step aside. */
	public static final double SPEED = 2.6, TURN = 26, TURN_PLAYER = 9;
	/** It flies straight that long at first, for all to see where it comes from, and gives up after so many ticks. */
	public static final int STRAIGHT = 1, GIVES_UP = 50;
	private static final double SLOWEST = 0.45;

	private HomingRules() {
	}

	/** Its next motion: turned by so many degrees at most, slower in a sharp bend so that it does not circle around them for ever. */
	public static Vec3 steer(Vec3 motion, Vec3 to, double degrees) {
		if (to.lengthSqr() < 1.0e-6) return motion;
		Vec3 now = motion.normalize(), wanted = to.normalize();
		if (now.lengthSqr() < 0.5) return wanted.scale(SPEED);
		double angle = Math.acos(Math.clamp(now.dot(wanted), -1, 1)), most = Math.toRadians(degrees);
		double speed = SPEED * (SLOWEST + (1 - SLOWEST) * Math.max(0, Math.cos(angle)));
		if (angle <= most) return wanted.scale(speed);
		// Around the axis of both; any will do when it has to turn right back.
		Vec3 axis = now.cross(wanted);
		if (axis.lengthSqr() < 1.0e-8) axis = Math.abs(now.y) < 0.9 ? now.cross(new Vec3(0, 1, 0)) : now.cross(new Vec3(1, 0, 0));
		Vec3 side = axis.normalize().cross(now);
		return now.scale(Math.cos(most)).add(side.scale(Math.sin(most))).scale(speed);
	}

	/** Whether a blow at that height above the feet is one in the eye: as large as the head is. */
	static boolean inTheEye(double up, double eye, double tall) {
		return Math.abs(up - eye) <= tall * 0.14;
	}
}
