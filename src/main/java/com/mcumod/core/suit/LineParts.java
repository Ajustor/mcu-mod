package com.mcumod.core.suit;

import com.mcumod.core.suit.PlatformParts.Painter;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Which model of the production line goes where at a tick of a piece: whoever draws it, the game or a preview, goes through this one list. Its arms
 * hold the tools of the suit-up platform. Models are in blocks around their own origin; a bone lies along +z from its joint, its back up. No
 * Minecraft types.
 */
public final class LineParts {

	/** Columns of blocks it is made of, from -x. */
	public static final int LONG = 5;
	private static final float QUARTER = (float) Math.PI / 2;
	/** Of the drum at the end of the belt. */
	private static final float DRUM = 0.09f, FIRST = 2.4f, FLAT = FIRST - (LineRig.END + DRUM), THICK = 0.06f;

	private LineParts() {
	}

	/** What never moves. */
	public static void bench(Painter to) {
		// A block up: their boxes may only reach from -16 to 32 pixels, and it is higher than two blocks.
		for (int i = 0; i < LONG; i++) to.draw("line/bench_" + i, new Matrix4f().translation(i - LONG / 2f, 1f, 0f));
	}

	/** @param t the tick of that piece */
	public static void moving(LineRig.Size size, SuitPiece piece, float t, Painter to) {
		for (float gone = LineRig.belt(t) % LineRig.PITCH; gone < FLAT + DRUM * QUARTER; gone += LineRig.PITCH) {
			Matrix4f slat = new Matrix4f().translation(FIRST - Math.min(gone, FLAT), LineRig.BELT - DRUM, 0f);
			to.draw("line/slat", slat.rotateZ(Math.max(0f, gone - FLAT) / DRUM).translate(0f, DRUM, 0f));
		}
		to.draw("line/disc", new Matrix4f().translation(LineRig.WORK, LineRig.BELT - 0.005f + 0.045f * LineRig.disc(t), 0f).rotateY(LineRig.turn(size, t)));
		to.draw("line/head", new Matrix4f().translation(LineRig.PRESS, LineRig.press(t), 0f));
		Vector3f metal = LineRig.metal(size, piece, t);
		if (metal != null) to.draw("line/metal", new Matrix4f().translation(LineRig.PRESS, LineRig.BELT, LineRig.pushed(t)).scale(metal.x, metal.y, metal.z));
		to.draw("line/gate", new Matrix4f().translation(LineRig.gate(t), LineRig.BELT, 0f));

		float hoist = LineRig.hoist(t), magnet = LineRig.magnet(size, piece, t), from = magnet + THICK, under = LineRig.BEAM - 0.1f;
		to.draw("line/trolley", new Matrix4f().translation(hoist, LineRig.BEAM, 0f));
		to.draw("line/magnet", new Matrix4f().translation(hoist, magnet, 0f));
		if (under > from) to.draw("line/cable", new Matrix4f().translation(hoist, from, 0f).scale(1f, under - from, 1f));
		to.draw("line/post", new Matrix4f().translation(LineRig.STAND, LineRig.FEET, 0f).scale(1f, LineRig.post(piece, t) - LineRig.FEET, 1f));
		for (int arm = 0; arm < 2; arm++) arm(LineRig.arm(size, piece, arm, t), arm, t, to);
	}

	private static void arm(LineRig.Arm arm, int which, float t, Painter to) {
		WorkshopArm bones = arm.bones();
		to.draw("line/carriage", new Matrix4f().translation(bones.foot()));
		to.draw("line/arm_upper", PlatformParts.bone(bones.foot(), bones.elbow(), bones.wrist()));
		to.draw("line/arm_fore", PlatformParts.bone(bones.elbow(), bones.wrist(), bones.foot()));
		Matrix4f hand = PlatformParts.bone(bones.wrist(), bones.tip(), new Vector3f(bones.wrist()).add(0f, 1f, 0.01f));
		to.draw(which == 0 ? "platform/driver" : "platform/welder", hand);
		if (which == 0) to.draw("platform/bit", new Matrix4f(hand).rotateZ(arm.hold() * t * 1.9f));
	}
}
