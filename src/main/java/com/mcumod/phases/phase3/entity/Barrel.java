package com.mcumod.phases.phase3.entity;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where the barrel of an aimed rifle ends, as {@code OutworldModel} draws it: what comes out of it leaves from there. The numbers are those of the drawing, in its
 * pixels; a test holds the two together.
 *
 * @param length from the hand to the mouth of the barrel
 * @param above  how much higher than the hand it is
 * @param size   how tall whoever holds it stands beside the drawing
 */
public record Barrel(float length, float above, float size) {

	/** The right shoulder, the hand from there, how that arm is held up, and what the feet stand on. */
	private static final Vector3f SHOULDER = new Vector3f(-5, 2, 0), HAND = new Vector3f(-1, 9, -0.4f);
	private static final float UP = (float) -Math.PI / 2, ACROSS = -0.42f, FEET = 24.016f;

	/** @param body which way the body is turned, @param head the head, @param pitch how far down it looks: in degrees */
	public Vec3 end(Vec3 feet, float body, float head, float pitch) {
		float down = (float) Math.toRadians(pitch), aside = (float) Math.toRadians(head - body);
		Vector3f at = turn(HAND, UP + down, ACROSS + aside).add(SHOULDER).add(turn(new Vector3f(0, -above, -length), down, aside)).mul(size / 16);
		double yaw = Math.toRadians(body), sin = Math.sin(yaw), cos = Math.cos(yaw);
		return feet.add(at.x * cos + at.z * sin, FEET * size / 16 - at.y, at.x * sin - at.z * cos);
	}

	private static Vector3f turn(Vector3f point, float x, float y) {
		return new Quaternionf().rotationZYX(0, y, x).transform(new Vector3f(point));
	}
}
