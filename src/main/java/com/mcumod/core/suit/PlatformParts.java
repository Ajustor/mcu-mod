package com.mcumod.core.suit;

import com.mcumod.core.suit.PlatformSequence.Manner;
import java.util.Set;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Which model of the platform goes where at a beat of its film: whoever draws it, the game or a preview, goes through this one list. Models are
 * in blocks around their own origin; a bone lies along +z from its joint, its back up. No Minecraft types.
 */
public final class PlatformParts {

	/** Takes one model and where it goes. */
	public interface Painter {
		void draw(String model, Matrix4f at);
	}

	private static final float QUARTER = (float) Math.PI / 2;
	/** How far a leaf slides, a little more than it is wide, and how deep it goes under the floor. */
	private static final float LEAF = PlatformRig.HATCH_HALF + 0.02f, UNDER = 0.075f;

	/** What the rough manner has of its own: iron arms, chains, coarser tools. */
	private static final Set<String> ROUGH = Set.of("carrier_upper", "carrier_fore", "clamp", "tool_upper", "tool_fore", "driver", "bit", "welder");

	private PlatformParts() {
	}

	/** What never moves. */
	public static void floor(Painter to) {
		for (int i = 0; i < 4; i++) {
			Matrix4f turned = new Matrix4f().rotationY(i * QUARTER);
			// Those are the models of the blocks of the floor, a block up; set back by half of one too, for they may not reach further than 32 pixels.
			to.draw("floor", new Matrix4f(turned).translate(0.5f, -1f, 0.5f));
			// The strip of the entrance, towards -z, is the one with the glass.
			to.draw(i == 2 ? "tray" : "inlay", turned.translate(-0.5f, -1f, 0.5f));
		}
		to.draw("disc", new Matrix4f().translation(-0.5f, -1f, -0.5f));
	}

	/** @param t the beat, already that of the manner */
	public static void moving(float t, Manner manner, Painter painter) {
		Painter to = manner == Manner.FINE ? painter : (model, at) -> painter.draw(ROUGH.contains(model) ? "rough_" + model : model, at);
		for (int hatch = 0; hatch < 4; hatch++) {
			Vector3f corner = PlatformRig.corner(hatch);
			float open = PlatformRig.hatch(hatch, t);
			for (int way = 0; way < 2; way++) {
				// Down first, then both the same way, towards the middle: the outer one, deeper, goes twice as far. There is no room at the edge.
				float in = -Math.signum(corner.z), slides = Math.max(0f, open * 1.25f - 0.25f) * LEAF * (1 + way);
				Matrix4f leaf = new Matrix4f().translation(corner.x, -UNDER * (1 + way) * Math.min(1f, open * 4f), corner.z + in * slides);
				to.draw("leaf", leaf.rotateY((way == 0 ? -in : in) * QUARTER));
			}
			if (open > 0f) to.draw("rack", new Matrix4f().translation(corner.x, PlatformRig.rack(hatch, t), corner.z));
		}
		for (int pair = 0; pair < 2; pair++) {
			for (float lies : new float[]{PlatformRig.CARRIER_COVER, PlatformRig.TOOL_COVER}) {
				float rest = (float) Math.toRadians(lies);
				Matrix4f cover = new Matrix4f().rotationY(-(pair == 0 ? rest : (float) Math.PI - rest));
				to.draw("cover", cover.translate(0f, -0.36f * PlatformRig.covers(t), 0f));
			}
			carrier(PlatformRig.carrier(pair, t), to);
			tool(PlatformRig.tool(pair, t), t, pair, to);
		}
		if (PlatformRig.glow(t) > 0.05f) for (int i = 0; i < 2; i++) to.draw("runner", new Matrix4f().rotationY(-PlatformRig.runs(t) + i * 2 * QUARTER));
	}

	private static void carriage(PlatformRig.Arm arm, Painter to) {
		to.draw("carriage", new Matrix4f().translation(arm.bones().foot()).rotateY(-arm.angle()));
	}

	private static void carrier(PlatformRig.Arm arm, Painter to) {
		carriage(arm, to);
		WorkshopArm bones = arm.bones();
		to.draw("carrier_upper", bone(bones.foot(), bones.elbow(), bones.wrist()));
		to.draw("carrier_fore", bone(bones.elbow(), bones.wrist(), bones.foot()));
		Matrix4f hand = bone(bones.wrist(), bones.tip(), new Vector3f(bones.wrist()).add(0f, 1f, 0.01f));
		to.draw("clamp", hand);
		for (int side = -1; side <= 1; side += 2) to.draw("finger", new Matrix4f(hand).translate(side * (0.17f - 0.06f * arm.hold()), 0f, 0.09f).rotateY(side < 0 ? 2 * QUARTER : 0f).scale(1f, 1f, side < 0 ? -1f : 1f));
	}

	private static void tool(PlatformRig.Arm arm, float t, int pair, Painter to) {
		carriage(arm, to);
		WorkshopArm bones = arm.bones();
		to.draw("tool_upper", bone(bones.foot(), bones.elbow(), bones.wrist()));
		to.draw("tool_fore", bone(bones.elbow(), bones.wrist(), bones.foot()));
		Matrix4f hand = bone(bones.wrist(), bones.tip(), new Vector3f(bones.wrist()).add(0f, 1f, 0.01f));
		to.draw(pair == 0 ? "driver" : "welder", hand);
		if (pair == 0) to.draw("bit", new Matrix4f(hand).rotateZ(arm.hold() * t * 1.9f));
	}

	/** Along +z from one point to another, its back away from a third one. */
	static Matrix4f bone(Vector3f from, Vector3f to, Vector3f belly) {
		Vector3f z = new Vector3f(to).sub(from).normalize(), y = new Vector3f(from).sub(belly);
		y.sub(new Vector3f(z).mul(z.dot(y)));
		if (y.lengthSquared() < 1e-8f) y.set(z.y, z.z, z.x).sub(new Vector3f(z).mul(z.y * z.x + z.z * z.y + z.x * z.z));
		y.normalize();
		Vector3f x = new Vector3f(y).cross(z);
		return new Matrix4f(x.x, x.y, x.z, 0f, y.x, y.y, y.z, 0f, z.x, z.y, z.z, 0f, from.x, from.y, from.z, 1f);
	}
}
