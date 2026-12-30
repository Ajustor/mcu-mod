package com.mcumod.phases.octopus;

import org.joml.Vector3d;
import org.joml.Vector3f;

/** Where a body stands and how it is turned: from the world to the pixels of its trunk and back, that of a model whose neck is at the origin. No Minecraft types. */
public final class BodyFrame {

	/** Players are drawn a little smaller than their model. */
	public static final float PIXEL = 0.9375f / 16f;
	/** Height of the neck, in pixels, see {@code LivingEntityRenderer}. */
	public static final float NECK = 24.016f;
	/** A crouching body: how much lower it is drawn, and its trunk, by how much lower again and how far it leans, see {@code HumanoidModel}. */
	static final float CROUCH = 2f / 0.9375f, STOOP = 3.2f, LEAN = 0.5f;
	private static final float LEAN_COS = (float) Math.cos(LEAN), LEAN_SIN = (float) Math.sin(LEAN);

	private double x, y, z;
	private float cos = 1f, sin, unit = PIXEL;
	private boolean crouches;
	private final Vector3f turned = new Vector3f();

	/** @param yaw of the body, in degrees */
	public BodyFrame set(double x, double y, double z, float yaw, float scale, boolean crouches) {
		double angle = Math.toRadians(yaw);
		cos = (float) Math.cos(angle);
		sin = (float) Math.sin(angle);
		unit = PIXEL * scale;
		this.x = x;
		this.y = y + (NECK - (crouches ? CROUCH + STOOP : 0f)) * unit;
		this.crouches = crouches;
		this.z = z;
		return this;
	}

	/** Blocks in a pixel. */
	public float unit() {
		return unit;
	}

	public Vector3f toBody(double wx, double wy, double wz, Vector3f to) {
		return turnToBody((float) (wx - x), (float) (wy - y), (float) (wz - z), to).div(unit);
	}

	public Vector3d toWorld(Vector3f at, Vector3d to) {
		turnToWorld(at.x, at.y, at.z, turned);
		return to.set(x + turned.x * unit, y + turned.y * unit, z + turned.z * unit);
	}

	/** A direction. */
	public Vector3f turnToBody(float wx, float wy, float wz, Vector3f to) {
		float y = -wy, z = wx * sin - wz * cos;
		return crouches ? to.set(wx * cos + wz * sin, y * LEAN_COS + z * LEAN_SIN, z * LEAN_COS - y * LEAN_SIN) : to.set(wx * cos + wz * sin, y, z);
	}

	public Vector3f turnToWorld(float bx, float by, float bz, Vector3f to) {
		if (crouches) {
			float y = by * LEAN_COS - bz * LEAN_SIN;
			bz = by * LEAN_SIN + bz * LEAN_COS;
			by = y;
		}
		return to.set(bx * cos + bz * sin, -by, bx * sin - bz * cos);
	}
}
