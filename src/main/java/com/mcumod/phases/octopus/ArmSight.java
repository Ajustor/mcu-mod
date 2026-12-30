package com.mcumod.phases.octopus;

import org.joml.Vector3f;

/**
 * The upper arms through the eyes of their wearer. Where they really are at rest nobody could see them: their claws are brought to both edges
 * of the screen, just enough to know that they are there. In front of the eyes: like in a model, x to the left, y down, z backwards, but from
 * the neck of a body that looks straight ahead. No Minecraft types, unit-tested.
 */
public final class ArmSight {

	/** How far above the neck the eyes are, and how far ahead the claws are brought, in pixels. */
	public static final float EYES = 3.65f, AHEAD = 22f;
	/** Half of what the lens of the hands sees upwards, at a distance of one. */
	public static final float LENS = (float) Math.tan(Math.toRadians(35));
	/** Around where the palm of an upper arm is at rest, see {@link ArmPoses}. */
	private static final float X = 13.5f, Y = -13f, Z = -8f;
	private static final float HIGH = 0.6f, MOVES = 0.45f, FURTHEST = 9f;

	private ArmSight() {
	}

	/**
	 * @param pose   what that arm really does; brought to the edge of the screen. It still moves with it, and leaves when it goes behind
	 * @param aspect how much wider than high the screen is
	 */
	public static ArmPose edge(int arm, ArmPose pose, float aspect) {
		int side = ArmChain.side(arm);
		float high = AHEAD * LENS, x = side * (pose.tip.x * side - X) * MOVES, y = (pose.tip.y - Y) * MOVES, z = (pose.tip.z - Z) * MOVES;
		float far = (float) Math.sqrt(x * x + y * y + z * z), most = far > FURTHEST ? FURTHEST / far : 1f, gone = ArmChain.smooth((pose.tip.z - 4f) / 14f);
		pose.tip.set(side * (aspect * high + 1.6f + 12f * gone) + Math.max(0f, side * x * most) * side, -EYES - HIGH * high + y * most, -AHEAD + z * most * 0.5f);
		pose.aim.add(side * -0.35f, 0.1f, -0.8f).normalize();
		pose.out.set(side * 1.1f, -0.5f, 0.2f);
		pose.bend.set(side * 0.8f, -0.45f, 0f);
		pose.coil = 0f;
		return pose;
	}

	/** Where the hands' lens shows it: 0 0 in the middle, 1 at the top; as many sideways, to the right. Nothing if it is not in front. */
	public static float[] screen(Vector3f at) {
		return at.z > -1f ? null : new float[]{at.x / at.z / LENS, (at.y + EYES) / at.z / LENS};
	}
}
