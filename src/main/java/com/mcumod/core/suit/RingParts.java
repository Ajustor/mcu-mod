package com.mcumod.core.suit;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Which model of the ring goes where, as {@link PlatformParts} does for the platform. No Minecraft types. */
public final class RingParts {

	/** Of its two ends, in radians: where they come out of the slots of the floor. */
	private static final float MIDDLE = 1.36f, END = (float) -Math.asin(RingRig.HEIGHT / MIDDLE), STEP = ((float) Math.PI - 2 * END) / RingRig.SEGMENTS;

	private RingParts() {
	}

	/** The ring itself, around the middle of the walkway. */
	public static void frame(PlatformParts.Painter to) {
		for (int i = 0; i < RingRig.SEGMENTS; i++) {
			to.draw(i % 3 == 1 ? "segment_lit" : "segment", new Matrix4f().translation(0f, RingRig.HEIGHT, 0f).rotateZ(END + (i + 0.5f) * STEP).translate(MIDDLE, 0f, 0f));
		}
		for (int side = -1; side <= 1; side += 2) to.draw("bogie", new Matrix4f().translation(side * MIDDLE * (float) Math.cos(END), 0f, 0f));
	}

	/** Its arms, in the space of whoever walks. @param off where they are from the middle of the ring */
	public static void arms(float t, Vector3f off, PlatformParts.Painter to) {
		for (int which = 0; which < RingRig.ARMS; which++) {
			PlatformRig.Arm arm = RingRig.FILM.arm(which, t, off);
			WorkshopArm bones = arm.bones();
			String build = which < 2 ? "long_" : "short_";
			to.draw("mount", new Matrix4f().translation(bones.foot()).rotateZ(arm.angle()));
			to.draw(build + "upper", PlatformParts.bone(bones.foot(), bones.elbow(), bones.wrist()));
			to.draw(build + "fore", PlatformParts.bone(bones.elbow(), bones.wrist(), bones.foot()));
			Matrix4f hand = PlatformParts.bone(bones.wrist(), bones.tip(), new Vector3f(bones.wrist()).add(0f, 1f, 0.01f));
			to.draw("clamp", hand);
			for (int side = -1; side <= 1; side += 2) to.draw("finger", new Matrix4f(hand).translate(side * (0.12f - 0.05f * arm.hold()), 0f, 0.05f));
		}
	}
}
