package com.mcumod.core.suit;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Which model of the ring goes where, as {@link PlatformParts} does for the platform. No Minecraft types. */
public final class RingParts {

	private static final float MIDDLE = 1.36f;
	/** Of its two ends, in radians: where they come out of the slots of the floor. */
	static final float END = (float) -Math.asin(RingRig.HEIGHT / MIDDLE);
	private static final float STEP = ((float) Math.PI - 2 * END) / RingRig.SEGMENTS;

	/** An arm of a machine, for whoever draws it: made of links, it needs no more than its bones. */
	public interface Hands {
		void draw(int which, PlatformRig.Arm arm, float out);
	}

	private RingParts() {
	}

	/** The ring itself, around the middle of the walkway. @param out see {@link RingFold} */
	public static void frame(float out, PlatformParts.Painter to) {
		if (out <= 0f) return;
		for (int i = 0; i < RingRig.SEGMENTS; i++) {
			int side = i < RingRig.SEGMENTS / 2 ? 1 : -1;
			float angle = END + (i + 0.5f) * STEP;
			if (!RingFold.isOut(angle, side, out)) continue;
			to.draw(i % 3 == 1 ? "segment_lit" : "segment", new Matrix4f().translation(0f, RingRig.HEIGHT, 0f).rotateZ(RingFold.angle(angle, side, out)).translate(MIDDLE, 0f, 0f));
		}
		float up = Math.min(1f, out * 4f);
		for (int side = -1; side <= 1; side += 2) to.draw("bogie", new Matrix4f().translation(side * MIDDLE * (float) Math.cos(END), 0.3f * (up - 1f), 0f));
	}

	/** Its arms, in the space of whoever walks: what they are fixed with, then each of them. @param off where they are from the middle of the ring */
	public static void arms(float t, Vector3f off, float out, PlatformParts.Painter to, Hands hands) {
		for (int which = 0; which < RingRig.ARMS; which++) {
			PlatformRig.Arm arm = RingRig.FILM.arm(which, t, off);
			int side = which % 2 == 0 ? 1 : -1;
			float angle = side > 0 ? arm.angle() : (float) Math.PI - (float) Math.IEEEremainder(Math.PI - arm.angle(), 2 * Math.PI);
			if (!RingFold.isOut(angle, side, out)) continue;
			if (out < 1f) {
				Matrix4f turn = RingFold.around(-side * (1f - out) * RingFold.TRAVEL, off);
				WorkshopArm bones = arm.bones();
				arm = new PlatformRig.Arm(new WorkshopArm(turn.transformPosition(new Vector3f(bones.foot())), turn.transformPosition(new Vector3f(bones.elbow())), turn.transformPosition(new Vector3f(bones.wrist())),
						turn.transformPosition(new Vector3f(bones.tip())), bones.reached()), RingFold.angle(arm.angle(), side, out), arm.hold());
			}
			to.draw("mount", new Matrix4f().translation(arm.bones().foot()).rotateZ(arm.angle()));
			hands.draw(which, arm, Math.min(1f, out * 1.6f - 0.6f));
		}
	}
}
