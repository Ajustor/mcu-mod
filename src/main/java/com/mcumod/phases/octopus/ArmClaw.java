package com.mcumod.phases.octopus;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The hand of an arm: three fingers of two bones around a palm, which is where the chain ends. Lengths of tools/gen_octopus.py, in pixels. No Minecraft types. */
public final class ArmClaw {

	public static final int FINGERS = 3;
	/** Where the fingers begin: along the arm from the end of its last link, and from its middle. */
	public static final float KNUCKLE = 1f, SPREAD = 1.25f;
	public static final float FIRST = 3f, SECOND = 3.5f;

	private ArmClaw() {
	}

	/** Of the first bone, outwards from straight ahead, in radians. @param open 0 shut, 1 wide */
	public static float first(float open) {
		return rad(14f + 48f * open);
	}

	/** Of the second one, back towards the middle. */
	public static float second(float open) {
		return -rad(40f + 18f * open);
	}

	/** How far ahead of the last joint the fingers end. */
	public static float reach(float open) {
		float a = first(open), b = a + second(open);
		return KNUCKLE + FIRST * (float) Math.cos(a) + SECOND * (float) Math.cos(b);
	}

	/** How the hand is turned from straight along +y: the last link, bent to where it looks. */
	public static Quaternionf turned(ArmChain chain, ArmPose pose, Quaternionf to) {
		int last = 3 * chain.links;
		Vector3f along = new Vector3f(chain.joints[last] - chain.joints[last - 3], chain.joints[last + 1] - chain.joints[last - 2], chain.joints[last + 2] - chain.joints[last - 1]).normalize(), aim = new Vector3f(pose.aim);
		if (pose.in > 0f) aim.lerp(along, ArmChain.smooth(pose.in * 5f)); // it follows its arm in
		return chain.turned(chain.links - 1, to).premul(new Quaternionf().rotationTo(along, aim)).rotateY(pose.roll);
	}

	private static float rad(float degrees) {
		return (float) Math.toRadians(degrees);
	}
}
