package com.mcumod.core.suit;

import com.mcumod.core.suit.PlatformRig.Load;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The ring that comes out of the floor: two halves, which slide out of the slots along the circle they make, with the arms on them and what
 * these hold, and meet at the top. What is not out yet is under the floor, and not drawn at all. No Minecraft types, unit-tested.
 */
public final class RingFold implements SuitFilm {

	/** How far each half goes, in radians: from the slot to the top. */
	static final float TRAVEL = (float) Math.PI / 2 - RingParts.END;
	private static final Matrix4f NOWHERE = new Matrix4f().scaling(0f);

	/** 0 all of it under the floor, 1 all of it out. */
	private float out = 1f;
	private final Vector3f off = new Vector3f();

	/** @param off where the wearer is from the middle of the ring */
	public RingFold set(float out, Vector3f off) {
		this.out = out;
		this.off.set(off);
		return this;
	}

	/** Where something on the ring is now. @param angle around the ring when it is out, 0 to the right and a quarter up; @param side 1 for the right half, -1 for the left */
	static float angle(float angle, int side, float out) {
		return angle - side * (1f - out) * TRAVEL;
	}

	/** Whether that has come through its slot. */
	static boolean isOut(float angle, int side, float out) {
		float now = angle(angle, side, out);
		return (side > 0 ? now : (float) Math.PI - now) >= RingParts.END;
	}

	/** Around the middle of the ring, in the space of whoever walks. */
	static Matrix4f around(float angle, Vector3f off) {
		return new Matrix4f().translation(-off.x, RingRig.HEIGHT - off.y, -off.z).rotateZ(angle).translate(off.x, off.y - RingRig.HEIGHT, off.z);
	}

	/** Which half carries it, and where on it, in degrees. */
	private static float[] carried(Load load, String limb) {
		return switch (load) {
			case RIGHT_ARM -> new float[] {1, 5};
			case LEFT_ARM -> new float[] {-1, 175};
			case LEGS -> limb.equals("left_leg") ? new float[] {-1, 205} : new float[] {1, -25};
			case TORSO -> new float[] {1, 62};
			case HELMET -> new float[] {-1, 118};
		};
	}

	@Override
	public Matrix4f place(Load load, String limb, float t) {
		Matrix4f at = RingRig.FILM.place(load, limb, t);
		float waits = 1f - PlatformRig.ease(t, taken(load), there(load));
		if (out >= 1f || waits <= 0f) return at;
		float[] by = carried(load, limb);
		int side = (int) by[0];
		if (!isOut((float) Math.toRadians(by[1]) - side * 0.15f, side, out)) return new Matrix4f(NOWHERE);
		return around(-side * (1f - out) * TRAVEL * waits, off).mul(at);
	}

	@Override
	public float open(Load load, int plate, float t) {
		return RingRig.FILM.open(load, plate, t);
	}

	@Override
	public float loose(Load load, int plate, float t) {
		return RingRig.FILM.loose(load, plate, t);
	}

	@Override
	public float taken(Load load) {
		return RingRig.FILM.taken(load);
	}

	@Override
	public float there(Load load) {
		return RingRig.FILM.there(load);
	}

	@Override
	public float shut(Load load) {
		return RingRig.FILM.shut(load);
	}
}
