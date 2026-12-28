package com.mcumod.client.render;

import com.mcumod.core.suit.GantrySequence;
import com.mcumod.core.suit.PlateSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What the four arms of the armor gantry do at a given time. Two carriers slide along the posts and fetch each part of a
 * piece behind the frame, its plates spread open; once it is around the body the plates shut one after the other while
 * two tools, on the platform, screw them on. Taking a suit off is the same film backwards.
 * Coordinates in blocks from the middle of the platform's top; the wearer usually looks towards -Z.
 */
public final class GantryArms {

	/** What is brought in one go. */
	public enum Limb { HEAD, BODY, ARMS, LEGS }

	/** The suit hangs that far behind the platform. */
	public static final double RACK_Z = 0.95;
	private static final Limb[][] TRIPS = {{Limb.LEGS}, {Limb.LEGS, Limb.BODY}, {Limb.BODY, Limb.ARMS}, {Limb.HEAD}};
	/** Where each of these is held: height, and half the width there. */
	private static final double[][] HEIGHT = {{0.2}, {0.55, 0.85}, {1.15, 1.1}, {1.7}}, HALF_WIDTH = {{0.34}, {0.34, 0.36}, {0.4, 0.62}, {0.36}};
	private static final int BODY = 0xFFFFFFFF, JOINT = 0xFF5A606A, ACCENT = 0xFFFFB020;
	/** Part of a slot spent going to the rack, shutting one plate, and one half of the shell. */
	private static final float FETCH = 0.35f, SHUT = 0.09f, DOOR = 0.15f;

	/**
	 * @param piece index of the piece being fitted, or -1
	 * @param part  how far it is, 0 when all of it hangs on the rack, 1 when it is shut
	 * @param trip  which part of it is being brought
	 */
	public record Moment(Vec3 carrier, Vec3 tool, int piece, float part, int trip, boolean working) {
	}

	private static final Vec3 CARRIER_REST = new Vec3(0.62, 1.75, 0.75), TOOL_REST = new Vec3(0.72, 0.35, -0.75);

	private GantryArms() {
	}

	/** @param time ticks since the start; goes on past the end of the sequence while the arms fold */
	public static Moment at(GantrySequence.Phase phase, float time) {
		if (phase == GantrySequence.Phase.IDLE) return new Moment(CARRIER_REST, TOOL_REST, -1, 0, 0, false);
		boolean on = phase == GantrySequence.Phase.ASSEMBLING;
		int last = SuitPiece.values().length - 1;
		float slot = GantrySequence.TICKS_PER_PIECE, all = slot * (last + 1), t = time - GantrySequence.LEAD_IN_TICKS;
		if (!on) t = all - t;
		if (t < 0) return new Moment(mix(grip(0, 0, 0), CARRIER_REST, -t / (on ? GantrySequence.LEAD_IN_TICKS : slot * 0.6f)), TOOL_REST, -1, 0, 0, false);
		if (t >= all) {
			float away = (t - all) / (on ? slot * 0.6f : GantrySequence.LEAD_IN_TICKS);
			return new Moment(mix(grip(last, TRIPS[last].length - 1, 1), CARRIER_REST, away), mix(screw(last, time), TOOL_REST, away), -1, 0, 0, false);
		}
		int step = (int) (t / slot);
		float l = t / slot - step, trip = tripLength(step);
		int k = Math.min(TRIPS[step].length - 1, (int) (l / trip));
		float u = Math.min(1f, l / trip - k);
		Vec3 carrier;
		if (u < FETCH) {
			Vec3 from = k > 0 ? grip(step, k - 1, 1) : step > 0 ? grip(step - 1, TRIPS[step - 1].length - 1, 1) : grip(0, 0, 0);
			carrier = mix(from, grip(step, k, 0), u / FETCH);
		} else {
			carrier = grip(step, k, fitted(step, k, l));
		}
		Vec3 tool = l < 0.12f && step > 0 ? mix(screw(step - 1, time), TOOL_REST, l / 0.12f) : mix(TOOL_REST, screw(step, time), (l - trip + 0.12f) / 0.12f);
		return new Moment(carrier, tool, step, l, k, l > trip && l < 0.97f);
	}

	private static float tripLength(int piece) {
		return TRIPS[piece].length == 1 ? 0.5f : 0.34f;
	}

	/** Index of the trip that brings that limb of a piece, or -1. */
	static int tripOf(int piece, Limb limb) {
		for (int k = 0; k < TRIPS[piece].length; k++) if (TRIPS[piece][k] == limb) return k;
		return -1;
	}

	/** Way of what that trip brings: 0 on the rack, 1 around the body. */
	static float fitted(int piece, int trip, float part) {
		float u = part / tripLength(piece) - trip;
		return smooth((u - FETCH) / (1 - FETCH));
	}

	/** 0 while that plate is spread open, 1 once shut; the inner shell goes first. */
	static float shut(int piece, int trip, float part, int plate, int plates) {
		float arrived = tripLength(piece) * (trip + 1), left = Math.min(0.4f, 0.97f - SHUT - arrived);
		return smooth((part - arrived - left * plate / plates) / SHUT);
	}

	/** 1 while the shell itself is open, 0 once shut: its two halves one after the other, with the plates they carry. */
	static float door(int piece, int trip, float part, boolean last) {
		float arrived = tripLength(piece) * (trip + 1), end = Math.min(arrived + 0.4f, 0.97f - SHUT) + SHUT;
		return PlateSequence.slam((part - (last ? end - DOOR : arrived)) / DOOR);
	}

	/** Where a carrier holds a part, on its way from the rack to the body. */
	private static Vec3 grip(int piece, int trip, float fitted) {
		return new Vec3(HALF_WIDTH[piece][trip], HEIGHT[piece][trip], RACK_Z * (1 - fitted));
	}

	/** Where a tool is on a piece: it goes from one screw to the next. */
	private static Vec3 screw(int piece, float time) {
		double hop = Math.floor(time / 4) % 3 - 1;
		return new Vec3(HALF_WIDTH[piece][0] * 0.8, HEIGHT[piece][0] + hop * 0.12, -0.26);
	}

	static Vec3 mix(Vec3 a, Vec3 b, float part) {
		return a.lerp(b, smooth(part));
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** @param side -1 or 1 */
	static void carrier(PoseStack.Pose pose, VertexConsumer vc, Vec3 tip, int side, int light) {
		Vec3 shoulder = new Vec3(side * 0.62, Mth.clamp(tip.y + 0.15, 0.25, 2.1), 0.48);
		joint(pose, vc, shoulder, 0.11, JOINT, light);
		Vec3 wrist = tip.add(side * 0.1, 0, 0);
		Vec3 elbow = elbow(shoulder, wrist, 0.62, new Vec3(side, 0.45, -0.25));
		segment(pose, vc, shoulder, elbow, 0.08, 0.06, light);
		segment(pose, vc, elbow, wrist, 0.06, 0.045, light);
		joint(pose, vc, elbow, 0.085, ACCENT, light);
		joint(pose, vc, wrist, 0.06, JOINT, light);
		// Two flat fingers on the edge of the piece.
		for (int finger = -1; finger <= 1; finger += 2) {
			Vec3 out = wrist.add(0, 0, finger * 0.09);
			GeometryUtil.beam(pose, vc, wrist, out, 0.02, 0.02, JOINT, light);
			GeometryUtil.beam(pose, vc, out, tip.add(-side * 0.03, 0, finger * 0.07), 0.02, 0.012, JOINT, light);
		}
	}

	static void tool(PoseStack.Pose pose, VertexConsumer vc, Vec3 tip, int side, float spin, int light) {
		Vec3 shoulder = new Vec3(side * 0.42, 0.08, -0.42);
		joint(pose, vc, shoulder.add(0, -0.03, 0), 0.1, JOINT, light);
		Vec3 back = new Vec3(side * 0.35, 0.05, -1).normalize();
		Vec3 wrist = tip.add(back.scale(0.16));
		Vec3 elbow = elbow(shoulder, wrist, 0.9, new Vec3(side * 0.8, 0.3, -1));
		segment(pose, vc, shoulder, elbow, 0.07, 0.055, light);
		segment(pose, vc, elbow, wrist, 0.055, 0.035, light);
		joint(pose, vc, elbow, 0.08, ACCENT, light);
		joint(pose, vc, wrist, 0.045, ACCENT, light);
		GeometryUtil.beam(pose, vc, wrist, tip, 0.022, 0.008, JOINT, light);
		// The chuck turns while it works.
		Vec3 chuck = wrist.lerp(tip, 0.35), across = new Vec3(Math.cos(spin), Math.sin(spin), 0).scale(0.045);
		GeometryUtil.beam(pose, vc, chuck.subtract(across), chuck.add(across), 0.015, 0.015, ACCENT, light);
	}

	private static void segment(PoseStack.Pose pose, VertexConsumer vc, Vec3 from, Vec3 to, double thick, double thin, int light) {
		GeometryUtil.beam(pose, vc, from, to, thick, thin, BODY, light);
		// A piston along it.
		Vec3 lift = new Vec3(0, thick + 0.015, 0);
		GeometryUtil.beam(pose, vc, from.add(lift), from.lerp(to, 0.7).add(lift), 0.018, 0.012, JOINT, light);
	}

	private static void joint(PoseStack.Pose pose, VertexConsumer vc, Vec3 at, double half, int color, int light) {
		GeometryUtil.box(pose, vc, (float) (at.x - half), (float) (at.y - half), (float) (at.z - half),
				(float) (at.x + half), (float) (at.y + half), (float) (at.z + half), color, light);
	}

	/** Two bones of the same length, or a little longer when the target is out of reach. */
	private static Vec3 elbow(Vec3 from, Vec3 to, double length, Vec3 towards) {
		Vec3 line = to.subtract(from);
		double half = line.length() / 2;
		if (half < 1e-4) return from.add(towards.normalize().scale(length));
		Vec3 along = line.scale(0.5 / half);
		Vec3 out = towards.subtract(along.scale(towards.dot(along)));
		double bend = Math.sqrt(Math.max(0.0004, length * length - half * half));
		return from.add(line.scale(0.5)).add(out.normalize().scale(bend));
	}
}
