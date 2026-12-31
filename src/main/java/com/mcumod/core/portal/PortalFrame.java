package com.mcumod.core.portal;

import net.minecraft.world.phys.Vec3;

/**
 * A round opening, upright or lying flat ({@link Tilt}): its centre and the direction one faces when walking out of it. Pure maths shared by the
 * server (crossing) and the client (view through the portal), so that what is seen is exactly where one arrives.
 *
 * @param yaw   Minecraft yaw of the exit direction, in degrees; for a flat one, which way its top points, reversed
 * @param pitch Minecraft pitch of the exit direction: see {@link Tilt}
 */
public record PortalFrame(Vec3 center, float yaw, float pitch, double radius) {

	public PortalFrame(Vec3 center, float yaw, double radius) {
		this(center, yaw, 0f, radius);
	}

	/** Direction of someone walking OUT of this opening. */
	public Vec3 normal() {
		if (!isUpright()) return new Vec3(0, facesUp() ? 1 : -1, 0);
		double a = Math.toRadians(yaw);
		return new Vec3(-Math.sin(a), 0, Math.cos(a));
	}

	public boolean isUpright() {
		return Math.abs(pitch) < 45;
	}

	/** Lies on the ground. */
	public boolean facesUp() {
		return pitch <= -45;
	}

	/** Along the disc, level. */
	public Vec3 right() {
		double a = Math.toRadians(yaw);
		return new Vec3(-Math.cos(a), 0, -Math.sin(a));
	}

	/** Along the disc, towards its top. */
	public Vec3 up() {
		return right().cross(normal());
	}

	/** Feet on a disc that lies on the ground: the ground itself keeps them from ever crossing it. */
	public boolean touches(Vec3 feet) {
		double side = side(feet);
		return facesUp() && side > -0.6 && side < 0.3 && above(feet, radius * 0.8);
	}

	/** Within that distance of the vertical line through the middle. */
	public boolean above(Vec3 position, double distance) {
		return position.subtract(center).multiply(1, 0, 1).lengthSqr() <= distance * distance;
	}

	/** Yaw difference applied to whoever goes in here and comes out of {@code exit}. */
	public float turn(PortalFrame exit) {
		return exit.yaw - yaw + 180f;
	}

	/** A turn around the vertical is enough for flat pairs too, as one end faces up and the other down. */
	public Vec3 rotate(Vec3 v, PortalFrame exit) {
		double a = Math.toRadians(turn(exit));
		double cos = Math.cos(a), sin = Math.sin(a);
		return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
	}

	/** Where a world position near this opening ends up near {@code exit}. */
	public Vec3 map(Vec3 position, PortalFrame exit) {
		return exit.center.add(rotate(position.subtract(center), exit));
	}

	/**
	 * Whether somebody who was at {@code from} and is at {@code to} now has come by way of this opening and {@code exit}: each place is within
	 * {@code reach} of its own end, and through them it was a short way.
	 */
	public boolean leads(PortalFrame exit, Vec3 from, Vec3 to, double reach) {
		return center.distanceTo(from) <= reach && exit.center.distanceTo(to) <= reach && map(from, exit).distanceTo(to) <= from.distanceTo(to) / 2;
	}

	/** Signed distance to the plane: positive on the side one walks out to. */
	public double side(Vec3 position) {
		return position.subtract(center).dot(normal());
	}

	/**
	 * True if moving from {@code from} to {@code to} goes through the disc, front to back. The back of a portal is
	 * not an entrance, so whoever just came out is not sucked back in.
	 */
	public boolean crossed(Vec3 from, Vec3 to) {
		double a = side(from), b = side(to);
		if (a <= 0 || b > 0) return false;
		Vec3 hit = from.lerp(to, a / (a - b));
		return hit.distanceToSqr(center) <= radius * radius;
	}
}
