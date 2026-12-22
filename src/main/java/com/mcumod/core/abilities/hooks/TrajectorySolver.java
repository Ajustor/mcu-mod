package com.mcumod.core.abilities.hooks;

import net.minecraft.world.phys.Vec3;

/**
 * Trajectory maths shared by thrown shields (v1), Mjolnir recall, beams and short portals (v2).
 * Stateless and side-agnostic: the server simulates, the client may use it to predict.
 */
public final class TrajectorySolver {

	private TrajectorySolver() {
	}

	/** Mirror reflection of {@code velocity} on a surface of normal {@code normal} (ricochet). */
	public static Vec3 reflect(Vec3 velocity, Vec3 normal) {
		Vec3 n = normal.normalize();
		return velocity.subtract(n.scale(2 * velocity.dot(n)));
	}

	/**
	 * Homing velocity toward a moving target (recall). Speed is capped, and the projectile slows down when
	 * close so it does not orbit the target.
	 */
	public static Vec3 homing(Vec3 position, Vec3 target, double maxSpeed) {
		Vec3 delta = target.subtract(position);
		double dist = delta.length();
		if (dist < 1.0e-6) return Vec3.ZERO;
		double speed = Math.min(maxSpeed, Math.max(0.4, dist * 0.5));
		return delta.scale(speed / dist);
	}

	/** True once a returning projectile is close enough to be caught. */
	public static boolean reached(Vec3 position, Vec3 target, double catchRadius) {
		return position.distanceToSqr(target) <= catchRadius * catchRadius;
	}
}
