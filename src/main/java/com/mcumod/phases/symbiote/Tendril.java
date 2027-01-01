package com.mcumod.phases.symbiote;

import org.joml.Vector3f;

/**
 * The shape of an arm of living matter: it leaves straight out of the body, bends to what it reaches for and stirs all along, less when it is stretched. Links of the same length, thinner and thinner. The same numbers
 * give the same shape on every screen. Nothing is made anew when it is shaped again: one is kept for each arm.
 */
public final class Tendril {

	public static final int LINKS = 14;
	/** Points the curve is measured with before it is cut into links. */
	private static final int FINE = 56;
	private static final float TIP = 0.25f;

	/** Where each link begins, x y z, and where the last one ends. */
	public final float[] joints = new float[3 * (LINKS + 1)];
	/** How thick it is at each of them, 1 at its root. */
	public final float[] thick = new float[LINKS + 1];

	private final float[] curve = new float[3 * (FINE + 1)], along = new float[FINE + 1];
	private final Vector3f way = new Vector3f(), side = new Vector3f(), up = new Vector3f();

	public Tendril() {
		for (int i = 0; i <= LINKS; i++) thick[i] = 1 - (1 - TIP) * i / LINKS;
	}

	/**
	 * @param out   which way it leaves the body, of length 1
	 * @param reach 0 drawn in, 1 when it holds {@code to}
	 * @param time  in ticks
	 * @param seed  no two of them stir together
	 */
	public void shape(Vector3f from, Vector3f out, Vector3f to, float reach, float time, int seed) {
		way.set(to).sub(from).mul(reach);
		float length = way.length(), bend = 0.45f * length, stir = (0.10f - 0.07f * reach) * length;
		if (length > 1e-5f) {
			// Two ways across it, whichever way it goes.
			side.set(Math.abs(way.y) < 0.9f * length ? 0 : 1, Math.abs(way.y) < 0.9f * length ? 1 : 0, 0).cross(way).normalize();
			up.set(way).cross(side).normalize();
		} else {
			side.zero();
			up.zero();
		}
		for (int i = 0; i <= FINE; i++) {
			float t = (float) i / FINE, free = (float) Math.sin(Math.PI * t), pull = 2 * t * (1 - t) * (1 - t) * bend;
			float a = stir * free * (float) Math.sin(7 * t - 0.45f * time + 2.1f * seed), b = stir * free * (float) Math.sin(5.3f * t - 0.37f * time + 3.7f * seed);
			curve[3 * i] = from.x + way.x * t + out.x * pull + side.x * a + up.x * b;
			curve[3 * i + 1] = from.y + way.y * t + out.y * pull + side.y * a + up.y * b;
			curve[3 * i + 2] = from.z + way.z * t + out.z * pull + side.z * a + up.z * b;
			if (i > 0) along[i] = along[i - 1] + (float) Math.sqrt(square(i, 0) + square(i, 1) + square(i, 2));
		}
		for (int i = 0, at = 0; i <= LINKS; i++) {
			float wanted = along[FINE] * i / LINKS;
			while (at < FINE - 1 && along[at + 1] < wanted) at++;
			float step = along[at + 1] - along[at], t = step < 1e-7f ? 0 : Math.min(1, (wanted - along[at]) / step);
			for (int axis = 0; axis < 3; axis++) joints[3 * i + axis] = curve[3 * at + axis] + (curve[3 * at + 3 + axis] - curve[3 * at + axis]) * t;
		}
	}

	private float square(int i, int axis) {
		float d = curve[3 * i + axis] - curve[3 * i - 3 + axis];
		return d * d;
	}
}
