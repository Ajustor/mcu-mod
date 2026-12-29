package com.mcumod.core.suit;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where everything on the suit-up platform is at a beat of {@link PlatformSequence}: hatches, racks, carriages, arms, and what they carry. The
 * suit comes in five loads that two pairs of arms bring in turn, a carrier and a tool each: one pair shuts a load while the other fetches the
 * next. In blocks from the middle of the floor, y up, its wearer looking towards -z, the side of the entrance, their right hand towards +x.
 * No Minecraft types, unit-tested.
 */
public final class PlatformRig {

	/** What is brought in one go. */
	public enum Load {
		LEGS(0, 0, 18, 33.5f, 49, 6, new Vector3f(0, 6, 0)), TORSO(1, 1, 35, 54, 71, 5, new Vector3f(0, 18, 0)),
		RIGHT_ARM(0, 2, 64, 79, 90, 3, new Vector3f(6, 18, 0)), LEFT_ARM(1, 3, 85, 99, 110, 3, new Vector3f(-6, 18, 0)),
		HELMET(0, 0, 104, 120, 134, 3, new Vector3f(0, 28, 0));

		/** The pair of arms that brings it, and the hatch it comes from. */
		public final int pair, hatch;
		/** Beats: taken from its rack, around the body, and its last plate shut. */
		public final float taken, there, shut;
		/** Plates, in the order they shut; the last of the helmet is the mask. */
		public final int plates;
		/** Its middle once worn, in pixels of a body from the ground. */
		private final Vector3f middle;

		Load(int pair, int hatch, float taken, float there, float shut, int plates, Vector3f middle) {
			this.pair = pair;
			this.hatch = hatch;
			this.taken = taken;
			this.there = there;
			this.shut = shut;
			this.plates = plates;
			this.middle = middle;
		}

		/** Middle once worn, in blocks. */
		public Vector3f middle() {
			return new Vector3f(middle).mul(PIXEL);
		}
	}

	/** An arm at a beat. @param hold how far the clamp is shut, or whether the tool is at work */
	public record Arm(WorkshopArm bones, float angle, float hold) {
	}

	/** Players are drawn a little smaller than their model. */
	public static final float PIXEL = 0.9375f / 16f;
	public static final float HALF = 2.5f, RING = 1.7f, HATCH = 31.5f / 16f, HATCH_HALF = 6.5f / 16f;
	/** Under the floor: where a rack waits, and where the parts lie under the glass. */
	private static final float PIT = -0.97f, TRAY_Y = -0.36f, TRAY_Z = -2.19f;
	/** Beats: all is out, the last mask is shut, all is away. */
	public static final float AWAKE = 18f, DONE = 134f, ASLEEP = 160f;
	public static final WorkshopArm.Build CARRIER = new WorkshopArm.Build(1.28f, 1.28f, 0.26f), TOOL = new WorkshopArm.Build(1.12f, 1.12f, 0.3f);
	/** Around the ring, in degrees from the side of its pair: where each arm lies, and its cover. */
	static final float CARRIER_COVER = 23.5f, TOOL_COVER = -33.5f;
	private static final float SHUTS = 5f, FOLDED = -0.27f;
	/** Of the hatches: right behind, left behind, right in front, left in front. */
	private static final int[][] CORNERS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}};
	/** Where the clamp holds each load, and which way the hand is from there: pixels of the body. */
	private static final float[][] GRIP = {{0, 7, 4.2f, 0, 0.25f, 1}, {0, 18, 4.4f, 0, 0.1f, 1}, {9.6f, 18, 1, 1, 0.15f, 0.5f}, {-9.6f, 18, 1, -1, 0.15f, 0.5f}, {0, 29, 6, 0, 0.35f, 1}};
	/** Where the tool screws each plate, in the same way. */
	private static final float[][][] SCREWS = {
			{{2.6f, 2, -4.4f}, {2.6f, 5.5f, -3.4f}, {2.6f, 9.5f, -3.4f}, {-1.2f, 9.5f, -3.4f}, {-1.2f, 5.5f, -3.4f}, {-1.2f, 2, -4.4f}},
			{{2.6f, 15, -4.2f}, {-2.6f, 15, -4.2f}, {3, 20, -4.2f}, {-3, 20, -4.2f}, {0, 22.6f, -4.2f}},
			{{6, 21, -3.6f}, {6, 16.5f, -3.6f}, {6, 13, -3.6f}}, {{-6, 21, -3.6f}, {-6, 16.5f, -3.6f}, {-6, 13, -3.6f}},
			{{5.2f, 28, -1}, {4.4f, 25.4f, -4.4f}, {4.6f, 30, -5.4f}}};

	private PlatformRig() {
	}

	/** When a piece of armour is on for good: the arms belong to the breastplate. */
	public static float worn(SuitPiece piece) {
		return switch (piece) {
			case BOOTS, LEGS -> Load.LEGS.shut;
			case CHEST -> Load.LEFT_ARM.shut;
			case HELMET -> Load.HELMET.shut;
		};
	}

	// ------------------------------------------------------------------------------------------------ the floor

	/** 0 shut, 1 with both its leaves under the floor. */
	public static float hatch(int hatch, float t) {
		return ease(t, 2f + hatch, 10f + hatch) * (1f - ease(t, 141f + 2 * hatch, 150f + 2 * hatch));
	}

	public static Vector3f corner(int hatch) {
		return new Vector3f(CORNERS[hatch][0] * HATCH, 0f, CORNERS[hatch][1] * HATCH);
	}

	/** Height of the top of a rack. The one that brought the legs goes down again for the helmet. */
	public static float rack(int hatch, float t) {
		float up = ease(t, 9f, 17f) * (1f - ease(t, 134f + 2 * hatch, 142f + 2 * hatch));
		if (hatch == 0) up *= 1f - ease(t, 38f, 50f) * (1f - ease(t, 76f, 90f));
		return PIT + (0.1f - PIT) * up;
	}

	/** The covers of the folded arms: 0 level with the floor, 1 out of the way. */
	public static float covers(float t) {
		return ease(t, 0f, 5f) * (1f - ease(t, 154f, ASLEEP));
	}

	/** Lamps and rail: how bright they are. */
	public static float glow(float t) {
		return ease(t, 0f, 8f) * (1f - ease(t, 148f, ASLEEP));
	}

	/** Where the light that runs along the rail is, in radians. */
	public static float runs(float t) {
		return t * 0.13f;
	}

	// ------------------------------------------------------------------------------------------------ the wearer

	/** How far the arms of the wearer are from their sides, in radians. For the breastplate, where its open doors cut them the least. */
	public static float armsOut(float t) {
		return keys(t, 0, 0.05f, 16, 0.3f, 35, 0.35f, 48, 1.3f, 68, 1.3f, 78, 0.5f, 110, 0.5f, 122, 0.2f, 140, 0.05f);
	}

	/** An arm of the wearer, turned around its shoulder. @param side 1 for the right one */
	private static Matrix4f sleeve(int side, float angle) {
		float x = side * 5 * PIXEL, y = 22 * PIXEL;
		return new Matrix4f().translate(x, y, 0f).rotateZ(side * angle).translate(-x, -y, 0f);
	}

	public static Matrix4f arm(int side, float t) {
		return sleeve(side, armsOut(t));
	}

	// ------------------------------------------------------------------------------------------------ the loads

	/** From where the wearer would have it on, standing straight, to where it is. */
	public static Matrix4f place(Load load, float t) {
		Vector3f middle = load.middle(), away = away(load, t);
		float lies = 1f - ease(t, 0f, 9f);
		Matrix4f at = new Matrix4f().translation(away);
		if (lies > 0f) {
			// On its back, along the glass, its front up.
			Quaternionf flat = new Quaternionf().rotationY((float) Math.PI / 2).rotateX((float) Math.PI / 2);
			at.translate(middle).rotate(new Quaternionf().slerp(flat, lies)).translate(-middle.x, -middle.y, -middle.z);
		}
		int side = side(load);
		return side == 0 ? at : at.mul(sleeve(side, armsOut(t) * ease(t, load.taken, load.there)));
	}

	private static int side(Load load) {
		return load == Load.RIGHT_ARM ? 1 : load == Load.LEFT_ARM ? -1 : 0;
	}

	/** How far its middle is from where it is worn. */
	private static Vector3f away(Load load, float t) {
		if (t >= load.there) return new Vector3f();
		Vector3f middle = load.middle(), corner = corner(load.hatch), rack = new Vector3f(corner.x, middle.y, corner.z).sub(middle);
		float low = load == Load.LEGS ? 0 : load == Load.HELMET ? 24 : 12;
		if (t < load.taken) {
			// The helmet waits below until the rack of the legs comes back for it.
			float top = load == Load.HELMET ? PIT + (rack(0, t) - PIT) * ease(t, 60f, 61f) : rack(load.hatch, t);
			rack.y = top - low * PIXEL;
			Vector3f tray = new Vector3f(new float[]{-1.1f, -0.36f, 0.27f, 0.58f, 1.13f}[load.ordinal()], TRAY_Y, TRAY_Z);
			if (load == Load.RIGHT_ARM || load == Load.LEFT_ARM) tray.set(0.38f, TRAY_Y, TRAY_Z + (load == Load.RIGHT_ARM ? 0.12f : -0.12f));
			// Down at once, below the arms that lie in the ring, then across.
			float down = ease(t, 0f, 4f), across = ease(t, 2f, 9f);
			tray.sub(middle);
			return new Vector3f(tray.x + (rack.x - tray.x) * across, tray.y + (rack.y - tray.y) * down, tray.z + (rack.z - tray.z) * across);
		}
		rack.y = 0.1f - low * PIXEL;
		int s = CORNERS[load.hatch][0];
		// Those from behind pass between the wearer and the foot of the arm that holds them.
		Vector3f lifted = new Vector3f(rack).add(0f, load == Load.LEGS ? 0.3f : 0.7f, 0f);
		if (CORNERS[load.hatch][1] > 0) lifted.add(-0.45f * s, 0f, -0.65f);
		Vector3f before = switch (load) {
			case LEGS -> new Vector3f(0f, 0.12f, 1.1f);
			case TORSO -> new Vector3f(0f, 0.1f, 1.15f);
			case HELMET -> new Vector3f(0f, 0.6f, 1.15f);
			default -> new Vector3f(s * 1.9f, 0.1f, 1.2f);
		};
		float u = ease(t, load.taken, load.there), v = 1f - u;
		return rack.mul(v * v * v).add(lifted.mul(3 * v * v * u)).add(before.mul(3 * v * u * u));
	}

	/** 1 while that plate is apart, 0 once shut. They come apart as the load leaves its rack, for it lies shut under the glass. */
	public static float open(Load load, int plate, float t) {
		if (t < load.there) return ease(t, load.taken - 1f, load.taken + 9f);
		return PlateSequence.slam((t - shuts(load, plate)) / SHUTS);
	}

	/** How far a plate is from what carries it: close on the way, or it would cut the arms of the wearer; apart once around the body, until it shuts. */
	public static float loose(Load load, int plate, float t) {
		return open(load, plate, t) * ease(t, load.there - 1f, load.there + 2f);
	}

	/** When a plate begins to shut. */
	public static float shuts(Load load, int plate) {
		return load.there + (load.shut - SHUTS - load.there) * plate / (load.plates - 1);
	}

	// ------------------------------------------------------------------------------------------------ the arms

	private static Vector3f on(Load load, float[] at, float t) {
		return place(load, t).transformPosition(new Vector3f(at[0], at[1], at[2]).mul(PIXEL));
	}

	/** Mirrors what is said of the arms of the right for those of the left. */
	private static Vector3f sided(int pair, float x, float y, float z) {
		return new Vector3f(pair == 0 ? x : -x, y, z);
	}

	private static float angle(int pair, float degrees) {
		return (float) Math.toRadians(pair == 0 ? degrees : 180f - degrees);
	}

	private static Vector3f foot(float angle, float t) {
		return new Vector3f(RING * (float) Math.cos(angle), FOLDED + (0.1f - FOLDED) * out(t), RING * (float) Math.sin(angle));
	}

	/** 0 while the arms lie in the ring, 1 once they are up. */
	public static float out(float t) {
		return ease(t, 3f, 15f) * (1f - ease(t, 143f, 156f));
	}

	/** A hand that lies in the ring beside its own foot, and the elbow further along. */
	private static WorkshopArm fold(WorkshopArm.Build build, Vector3f foot, float angle, int way, float t, Vector3f tip, Vector3f back, Vector3f towards) {
		float up = out(t), turn = angle + way * (float) Math.asin(build.upper() / (2 * RING));
		// Both bones along the ring, one over the other.
		Vector3f along = new Vector3f((float) -Math.sin(turn) * way, 0f, (float) Math.cos(turn) * way);
		Vector3f lies = new Vector3f(along).mul(build.hand()).add(foot).add(0f, 0.14f, 0f);
		return WorkshopArm.reach(build, foot, lies.lerp(tip, up), new Vector3f(along).negate().lerp(new Vector3f(back).normalize(), up).add(0f, 0.3f * up * (1f - up), 0f), along.lerp(towards, up));
	}

	public static Arm carrier(int pair, float t) {
		float degrees = pair == 0 ? keys(t, 0, 44, 3, 44, 17, 82, 33, 86, 42, 56, 49, 56, 63, 2, 66, 2, 79, 34, 91, 34, 104, 82, 120, 86, 135, 80, 144, 44)
				: keys(t, 0, 44, 3, 44, 17, 60, 25, 60, 50, 86, 71, 80, 84, 2, 87, 2, 99, 34, 111, 34, 126, 44);
		float angle = angle(pair, degrees);
		Vector3f foot = foot(angle, t), waits = sided(pair, 1.45f, 1.25f, 1.45f), aside = sided(pair, 0.8f, 0.5f, 1f);
		// It goes from one load to the next, and waits in between or at either end.
		Vector3f tip = new Vector3f(waits), back = new Vector3f(aside);
		float hold = 0f;
		Load before = null;
		for (Load load : Load.values()) {
			if (load.pair != pair) continue;
			float leaves = before == null ? 6f : before.shut + 0.5f, comes = ease(t, leaves, load.taken);
			if (comes > 0f) {
				float when = Math.max(t, load.taken);
				Vector3f grip = on(load, GRIP[load.ordinal()], when), hand = place(load, when).transformDirection(sidedHand(load));
				// Over what is around, not through it.
				float over = before == null ? 0f : (float) Math.sin(Math.PI * comes);
				Vector3f off = new Vector3f(hand).normalize(0.4f * (1f - ease(t, load.taken - 6f, load.taken)));
				tip.lerp(grip.add(off), comes);
				if (before == null) tip.add(new Vector3f(0f, 0.4f, 0.25f).mul((float) Math.sin(Math.PI * comes)));
				else tip.add(sided(pair, 0.8f * over, 0.2f * over, 0.2f * over));
				back.normalize().lerp(hand.normalize(), comes);
			}
			if (t >= load.taken - 2f) hold = ease(t, load.taken - 2f, load.taken) * (1f - ease(t, load.shut, load.shut + 2f));
			if (t > load.shut) tip.add(new Vector3f(back).normalize(0.35f * ease(t, load.shut, load.shut + 4f) * (1f - ease(t, load.shut + 5f, load.shut + 11f))));
			before = load;
		}
		float rests = ease(t, before.shut, before.shut + 11f);
		tip.lerp(waits, rests).add(sided(pair, 0.3f, 0.2f, 0.3f).mul((float) Math.sin(Math.PI * rests)));
		back.lerp(aside, rests);
		return new Arm(fold(CARRIER, foot, angle, pair == 0 ? -1 : 1, t, tip, back, new Vector3f(sided(pair, 0.1f, 1f, 0f)).lerp(sided(pair, 1f, 0.3f, -0.6f), Math.max(rests, aside(pair, t)))), angle, hold);
	}

	/** 1 while the elbow keeps to the side: for the torso to go by above the legs, and when the hand goes by above the foot. */
	private static float aside(int pair, float t) {
		if (pair == 1) return ease(t, 76f, 90f);
		return ease(t, Load.LEGS.there - 1f, Load.LEGS.there + 8f) * (1f - ease(t, Load.LEGS.shut, Load.LEGS.shut + 13f)) + ease(t, 81f, 91f);
	}

	private static Vector3f sidedHand(Load load) {
		float[] grip = GRIP[load.ordinal()];
		return new Vector3f(grip[3], grip[4], grip[5]);
	}

	public static Arm tool(int pair, float t) {
		float degrees = pair == 0 ? keys(t, 0, -52, 5, -52, 34, -38, 49, -38, 60, -68, 73, -68, 81, -36, 92, -36, 120, -34, 136, -34, 144, -52)
				: keys(t, 0, -52, 5, -52, 54, -42, 71, -42, 80, -68, 93, -68, 101, -36, 112, -36, 124, -52);
		float angle = angle(pair, degrees), work = 0f;
		Vector3f waits = sided(pair, 1.5f, 1.05f, -0.55f), tip = new Vector3f(waits);
		Vector3f away = sided(pair, 0.55f, 0.35f, -1f);
		for (Load load : Load.values()) {
			if (load.pair != pair) continue;
			float near = ease(t, load.there - 6f, load.there + 1.5f) * (1f - ease(t, load.shut, load.shut + 7f));
			if (near == 0f) continue;
			Vector3f at = screw(load, 0, t);
			float off = 1f;
			for (int plate = 0; plate < load.plates; plate++) {
				float hits = shuts(load, plate) + SHUTS * 0.7f, next = plate + 1 < load.plates ? shuts(load, plate + 1) + SHUTS * 0.7f : load.shut + 9f;
				if (plate + 1 < load.plates) at.lerp(screw(load, plate + 1, t), ease(t, hits + 1f, next));
				off = Math.min(off, Math.max(1f - ease(t, hits - 1f, hits), ease(t, hits + 1f, hits + 2f)));
			}
			tip.lerp(at.add(new Vector3f(away).normalize(0.16f * off)), near);
			work = Math.max(work, 1f - off);
		}
		return new Arm(fold(TOOL, foot(angle, t), angle, pair == 0 ? 1 : -1, t, tip, away, sided(pair, 0.9f, 0.7f, 0.2f)), angle, work);
	}

	private static Vector3f screw(Load load, int plate, float t) {
		return on(load, SCREWS[load.ordinal()][plate], Math.max(t, load.there));
	}

	// ------------------------------------------------------------------------------------------------ between two moments

	/** From one value to the next, stopping at each. */
	private static float keys(float t, float... keys) {
		for (int i = 2; i < keys.length; i += 2) if (t < keys[i]) return keys[i - 1] + (keys[i + 1] - keys[i - 1]) * ease(t, keys[i - 2], keys[i]);
		return keys[keys.length - 1];
	}

	static float ease(float t, float from, float to) {
		float x = Math.max(0f, Math.min(1f, (t - from) / (to - from)));
		return x * x * (3f - 2f * x);
	}
}
