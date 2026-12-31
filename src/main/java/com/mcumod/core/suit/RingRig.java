package com.mcumod.core.suit;

import com.mcumod.core.suit.PlatformRig.Load;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The ring that walks along with somebody: where its arms and the plates are, by how many blocks have been walked. In the space of whoever walks,
 * who looks towards -z. The loads wait all around inside the ring, each held by its arms. No Minecraft types, unit-tested.
 */
public final class RingRig implements SuitFilm {

	public static final RingRig FILM = new RingRig();

	/** Blocks: height of its middle, and where its arms are fixed. */
	public static final float HEIGHT = 1.15f, INSIDE = 1.27f;
	public static final int ARMS = 6, SEGMENTS = 24;
	public static final WorkshopArm.Build LONG = new WorkshopArm.Build(0.55f, 0.55f, 0.14f), SHORT = new WorkshopArm.Build(0.48f, 0.48f, 0.14f);

	/** Blocks walked when each load is taken, is around the body, and is shut; by {@link Load}. */
	private static final float[][] WHEN = {{1.1f, 2.1f, 3f}, {2.4f, 3.7f, 4.6f}, {3.7f, 4.8f, 5.3f}, {4f, 5.2f, 5.7f}, {5.4f, 6.6f, 7.4f}};
	private static final float SHUTS = 0.35f, STEP = 0.42f, HIP = 12 * PlatformRig.PIXEL;
	/** Of the arms: two above for the torso and the helmet, one on each side for an arm, two below for the legs. Degrees around the ring. */
	private static final float[] ANGLES = {62, 118, 8, 172, -32, -148};

	private RingRig() {
	}

	/** Blocks walked when a piece of armour is on for good. */
	public static float worn(SuitPiece piece) {
		return FILM.shut(switch (piece) {
			case BOOTS, LEGS -> Load.LEGS;
			case CHEST -> Load.LEFT_ARM;
			case HELMET -> Load.HELMET;
		});
	}

	@Override
	public float taken(Load load) {
		return WHEN[load.ordinal()][0];
	}

	@Override
	public float there(Load load) {
		return WHEN[load.ordinal()][1];
	}

	@Override
	public float shut(Load load) {
		return WHEN[load.ordinal()][2];
	}

	private static int side(Load load, String limb) {
		return switch (load) {
			case LEGS -> limb.equals("left_leg") ? -1 : 1;
			case RIGHT_ARM -> 1;
			case LEFT_ARM -> -1;
			case TORSO, HELMET -> 0;
		};
	}

	/** How far it is from where it is worn. */
	private Vector3f away(Load load, String limb, float t) {
		float u = PlatformRig.ease(t, taken(load), there(load)), v = 1f - u;
		if (v <= 0f) return new Vector3f();
		int side = side(load, limb);
		Vector3f waits = switch (load) {
			case LEGS -> new Vector3f(side * 0.68f, 0.3f, 0f);
			case RIGHT_ARM, LEFT_ARM -> new Vector3f(side * 0.6f, 0.05f, 0f);
			case TORSO -> new Vector3f(0f, 0.98f, 0.42f);
			case HELMET -> new Vector3f(0f, 0.6f, -0.52f);
		}, by = switch (load) {
			// The belt goes round the back of the legs.
			case LEGS -> limb.equals("body") ? new Vector3f(0.5f, 0.2f, 0.7f) : new Vector3f(side * 0.35f, 0.1f, 0f);
			case RIGHT_ARM, LEFT_ARM -> new Vector3f(side * 0.35f, 0f, 0f);
			case TORSO -> new Vector3f(0f, 0.3f, 1.05f);
			case HELMET -> new Vector3f(0f, 0.42f, -0.3f);
		};
		return waits.mul(v * v).add(by.mul(2f * v * u));
	}

	@Override
	public Matrix4f place(Load load, String limb, float t) {
		Matrix4f at = new Matrix4f().translation(away(load, limb, t));
		if (load == Load.LEGS && !limb.equals("body")) return at.translate(0f, HIP, 0f).rotateX(-stride(side(load, limb), t) * PlatformRig.ease(t, taken(load), there(load))).translate(0f, -HIP, 0f);
		return load == Load.RIGHT_ARM || load == Load.LEFT_ARM ? at.mul(PlatformRig.sleeve(side(load, limb), armsOut(t) * PlatformRig.ease(t, taken(load), there(load)))) : at;
	}

	@Override
	public float open(Load load, int plate, float t) {
		if (t < there(load)) return PlatformRig.ease(t, taken(load), (taken(load) + there(load)) / 2f);
		return PlateSequence.slam((t - shuts(load, plate)) / SHUTS);
	}

	@Override
	public float loose(Load load, int plate, float t) {
		return open(load, plate, t) * PlatformRig.ease(t, there(load) - 0.3f, there(load));
	}

	private float shuts(Load load, int plate) {
		return there(load) + (shut(load) - SHUTS - there(load)) * plate / (load.plates - 1);
	}

	// ------------------------------------------------------------------------------------------------ the wearer

	/** How far their arms are from their sides, in radians. */
	public static float armsOut(float t) {
		return PlatformRig.keys(t, 0, 0.05f, 1.9f, 0.1f, 3.4f, 1.15f, 4.4f, 1.15f, 5f, 0.45f, 5.7f, 0.45f, 6.6f, 0.05f);
	}

	/** How far forward or back that leg is, in radians: they walk on while it is seen to, a step to three quarters of a block. @param side 1 for the right one */
	public static float stride(int side, float t) {
		return side * STEP * (float) Math.sin(t * Math.PI / 0.75);
	}

	/** 0 to 1: how far their arms, their legs and their head do as the ring wants. */
	public static float arms(float t) {
		return PlatformRig.ease(t, 1.7f, 2.4f) * (1f - PlatformRig.ease(t, 5.9f, 6.8f));
	}

	public static float legs(float t) {
		return PlatformRig.ease(t, 1.5f, 2f) * (1f - PlatformRig.ease(t, 3f, 3.4f));
	}

	public static float head(float t) {
		return PlatformRig.ease(t, 5.9f, 6.4f) * (1f - PlatformRig.ease(t, 7.4f, 7.8f));
	}

	// ------------------------------------------------------------------------------------------------ the arms

	private Vector3f grip(Load load, int side, float t) {
		float[] at = switch (load) {
			case LEGS -> new float[] {4.7f, 7, 0};
			case TORSO -> new float[] {3.4f, 23.6f, 1.4f};
			case RIGHT_ARM, LEFT_ARM -> new float[] {8.6f, 17.5f, 0};
			case HELMET -> new float[] {4.8f, 29, 0};
		};
		return place(load, side > 0 ? "right_leg" : "left_leg", t).transformPosition(new Vector3f(side * at[0], at[1], at[2]).mul(PlatformRig.PIXEL));
	}

	/** Holds that load until it is shut, then goes back to where it waited for it. */
	private Vector3f holds(Load load, int side, float t) {
		return grip(load, side, Math.min(t, shut(load))).lerp(grip(load, side, 0f), PlatformRig.ease(t, shut(load) + 0.1f, shut(load) + 0.7f));
	}

	/** How far the clamp of that arm is shut. */
	private float hold(Load load, float t) {
		return 1f - PlatformRig.ease(t, shut(load), shut(load) + 0.15f);
	}

	/** One of the {@link #ARMS}. @param off where the wearer is from the middle of the ring */
	public PlatformRig.Arm arm(int which, float t, Vector3f off) {
		float angle = (float) Math.toRadians(ANGLES[which]);
		int side = which % 2 == 0 ? 1 : -1;
		Vector3f foot = new Vector3f(INSIDE * (float) Math.cos(angle), HEIGHT + INSIDE * (float) Math.sin(angle), 0f).sub(off), tip;
		float hold;
		if (which < 2) {
			// First the torso, then the helmet, which waited beside it.
			float next = PlatformRig.ease(t, shut(Load.TORSO) + 0.1f, taken(Load.HELMET)), back = PlatformRig.ease(t, shut(Load.HELMET) + 0.1f, DONE);
			tip = grip(Load.TORSO, side, Math.min(t, shut(Load.TORSO))).lerp(grip(Load.HELMET, side, Math.min(t, shut(Load.HELMET))), next).lerp(grip(Load.TORSO, side, 0f), back);
			hold = t < shut(Load.TORSO) + 0.15f ? hold(Load.TORSO, t) : next * hold(Load.HELMET, t);
		} else {
			Load load = which > 3 ? Load.LEGS : side > 0 ? Load.RIGHT_ARM : Load.LEFT_ARM;
			tip = holds(load, side, t);
			hold = hold(load, t);
		}
		Vector3f out = new Vector3f(foot).sub(tip).add(0f, 0f, 0.05f);
		return new PlatformRig.Arm(WorkshopArm.reach(which < 2 ? LONG : SHORT, foot, tip, out, which < 2 ? new Vector3f(side, 0f, 0.3f) : new Vector3f(side * 0.2f, which < 4 ? 0.6f : -0.3f, 0.5f)), angle, hold);
	}

	private static final float DONE = RingWalk.DONE - 0.1f;
}
