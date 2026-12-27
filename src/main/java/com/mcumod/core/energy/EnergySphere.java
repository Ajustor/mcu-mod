package com.mcumod.core.energy;

import net.minecraft.world.phys.Vec3;

/** The surface of a round shield, and what crosses it. */
public record EnergySphere(Vec3 centre, double radius) {

	public boolean holds(Vec3 at) {
		return at.distanceToSqr(centre) < radius * radius;
	}

	/** How far outside the surface, negative inside. */
	public double beyond(Vec3 at) {
		return at.distanceTo(centre) - radius;
	}

	/** Whether the surface is between the two. */
	public boolean separates(Vec3 one, Vec3 other) {
		return holds(one) != holds(other);
	}

	/** Where something that comes from outside meets the surface, null if it does not. */
	public Vec3 entry(Vec3 from, Vec3 to) {
		if (holds(from)) return null;
		Vec3 way = to.subtract(from), away = from.subtract(centre);
		double a = way.lengthSqr(), b = away.dot(way), c = away.lengthSqr() - radius * radius, det = b * b - a * c;
		if (a < 1.0e-12 || b >= 0 || det < 0) return null;
		double t = (-b - Math.sqrt(det)) / a;
		return t > 1 ? null : from.add(way.scale(Math.max(0, t)));
	}

	/** Which way is out, seen from there. */
	public Vec3 outwards(Vec3 at) {
		Vec3 out = at.subtract(centre);
		return out.lengthSqr() < 1.0e-9 ? new Vec3(0, 1, 0) : out.normalize();
	}

	/** The nearest point of the surface, {@code margin} outside of it. */
	public Vec3 surface(Vec3 at, double margin) {
		return centre.add(outwards(at).scale(radius + margin));
	}

	/** What is left of a speed thrown back by the surface. */
	public Vec3 bounce(Vec3 at, Vec3 speed, double keeps) {
		Vec3 out = outwards(at);
		double in = speed.dot(out);
		return (in < 0 ? speed.subtract(out.scale(2 * in)) : speed).scale(keeps);
	}
}
