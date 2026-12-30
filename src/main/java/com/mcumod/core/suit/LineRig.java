package com.mcumod.core.suit;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where everything on the production line is at a tick of a piece ({@link LineSequence}): it is pressed out of hot metal, two arms shut its plates,
 * a gate paints it, and a hoist takes it to the stand. In blocks from the middle of the machine, on the ground, y up; one stands before it on the side
 * of -z, and what it makes comes from +x, looks towards -z and ends up at -x. No Minecraft types, unit-tested.
 */
public final class LineRig {

	/** The suits it makes are of two sizes. */
	public enum Size {
		PLAIN(41f,
				new Form(0f, 5.5f, 4.8f, 3.6f, 0.15f, new float[][]{{-1.9f, 1.2f, -3.7f}, {4.8f, 2.9f, 0}, {-1.9f, 3.6f, -3}, {4.1f, 5, 0}, {1.9f, 1.2f, -3.7f}, {-4.8f, 2.9f, 0}, {1.9f, 3.6f, -3}, {-4.1f, 5, 0}}),
				new Form(0f, 15f, 4.7f, 2.9f, 0.36f, new float[][]{{-1.9f, 8.6f, -2.8f}, {4.7f, 9.5f, 0}, {-2.5f, 13.9f, -2.7f}, {4.2f, 13.5f, 0}, {1.9f, 8.6f, -2.8f}, {-4.7f, 9.5f, 0}, {2.5f, 13.9f, -2.7f}, {-4.2f, 13.5f, 0}}),
				new Form(12f, 25.1f, 9.2f, 3.3f, 0.24f, new float[][]{{-2.5f, 21, -3.4f}, {8.9f, 23, -0.5f}, {-1.5f, 17.6f, -3}, {9.2f, 15.6f, 0}, {2.5f, 21, -3.4f}, {-8.9f, 23, -0.5f}, {1.5f, 17.6f, -3}, {-9.2f, 15.6f, 0}}),
				new Form(23.2f, 32.8f, 4.9f, 5.3f, 0.16f, new float[][]{{-2, 26, -5.2f}, {4.9f, 27.5f, 0}, {-1.8f, 30.8f, -5}, {4.6f, 31, 1}, {2, 26, -5.2f}, {-4.9f, 27.5f, 0}, {1.8f, 30.8f, -5}, {-4.6f, 31, 1}})),
		/** The Mark 44 and its shoulders. */
		WIDE(24f,
				new Form(0f, 6f, 7.1f, 5.5f, 0.15f, new float[][]{{-3.5f, 1, -5.6f}, {7.1f, 2.5f, 0}, {-3.5f, 4.6f, -4.9f}, {6.7f, 5, 0}, {3.5f, 1, -5.6f}, {-7.1f, 2.5f, 0}, {3.5f, 4.6f, -4.9f}, {-6.7f, 5, 0}}),
				new Form(4.8f, 14.6f, 6.8f, 4.8f, 0.14f, new float[][]{{-3, 6.2f, -4}, {6.9f, 9, 0}, {-2, 13.3f, -4.9f}, {5.3f, 14, 0}, {3, 6.2f, -4}, {-6.9f, 9, 0}, {2, 13.3f, -4.9f}, {-5.3f, 14, 0}}),
				new Form(8f, 27.2f, 14.2f, 6.5f, 0.43f, new float[][]{{-13.4f, 25, 0}, {5, 27, 7.3f}, {-13.4f, 22.5f, 1}, {5, 21.5f, 7.3f}, {13.4f, 25, 0}, {-5, 27, 7.3f}, {13.4f, 22.5f, 1}, {-5, 21.5f, 7.3f}}),
				new Form(23.2f, 32.8f, 4.9f, 5.3f, 0.31f, PLAIN.of(SuitPiece.HELMET).touches));

		/** Degrees it is turned by, for the arms to come to its front. */
		private final float turn;
		private final Form boots, legs, chest, helmet;

		Size(float turn, Form boots, Form legs, Form chest, Form helmet) {
			this.turn = turn;
			this.boots = boots;
			this.legs = legs;
			this.chest = chest;
			this.helmet = helmet;
		}

		public Form of(SuitPiece piece) {
			return switch (piece) {
				case BOOTS -> boots;
				case LEGS -> legs;
				case CHEST -> chest;
				case HELMET -> helmet;
			};
		}
	}

	/**
	 * How big a piece is, in pixels of a body from the ground, its right hand towards +x.
	 *
	 * @param top     where the hoist holds it
	 * @param lift    blocks it has to be held above its place, to go over what is already there
	 * @param touches where the tools come, one after the other: {@link #arm} says which one
	 */
	public record Form(float low, float top, float halfX, float halfZ, float lift, float[][] touches) {
	}

	/** An arm at a tick. @param hold whether its tool is at work */
	public record Arm(WorkshopArm bones, float hold) {
	}

	/** Players are drawn a little smaller than their model. */
	public static final float PIXEL = PlatformRig.PIXEL;
	/** Along the machine. */
	public static final float PRESS = 1.6f, WORK = 0f, END = -0.8f, STAND = -1.68f;
	/** Heights: the top of the belt, that of the stand, and what the hoist runs under. */
	public static final float BELT = 0.8f, FEET = 0.1f, BEAM = 2.5f;
	/** Of the press, open. */
	public static final float OPEN = 2.12f;
	/** On either side of the piece: where the gate waits, and how wide its opening is. */
	public static final float GATE = 1f, GATE_HALF = 0.56f, GATE_TOP = 2.09f;
	/** Where the arms stand. */
	public static final float RAIL_X = 0.552f, RAIL_Y = 1.153f, RAIL_Z = 0.711f;
	/** As far back as an elbow may go. */
	private static final float BEHIND = 0.95f;
	public static final WorkshopArm.Build ARM = new WorkshopArm.Build(0.682f, 0.682f, 0.3f);
	/** Between two slats of the belt; it goes by a whole number of them for each piece. */
	public static final float PITCH = (PRESS - WORK) / 10f;

	/** Ticks: flat metal becomes a piece, all its plates are shut, it is painted, held by the hoist, on the stand for good. */
	public static final float DRAWN = 59f, SHUT = 262f, PAINTED = 304f, HELD = 339f;
	public static final int PLACED = 377;
	/** How many times a tool touches it. */
	public static final int TOUCHES = 8;
	private static final float[] AT = {140, 156, 172, 188, 216, 230, 244, 258};
	/** 0 for the arm of the side of the press, that screws; 1 for the other, that welds. */
	private static final int[] BY = {1, 0, 1, 0, 0, 1, 0, 1};
	/** Ticks a plate takes to shut, and those the tool stays on it. */
	private static final float SHUTS = 5f, STAYS = 5f;
	private static final float RISES = 0.04f;

	private LineRig() {
	}

	// ------------------------------------------------------------------------------------------------ the belt and the press

	/** Where on the belt the piece is. */
	public static float along(float t) {
		return PRESS + (WORK - PRESS) * ease(t, 98f, 124f);
	}

	/** How far behind the middle of the press the metal is, as it comes out of its furnace. */
	public static float pushed(float t) {
		return 0.8f * (1f - ease(t, 1f, 15f));
	}

	/** How far the belt has gone, since the piece before. */
	public static float belt(float t) {
		return PRESS - along(t);
	}

	/** Height of the under side of the press. */
	public static float press(float t) {
		return keys(t, 15, OPEN, 26, BELT + 0.1f, 33, BELT + 0.5f, 41, BELT + 0.06f, 48, BELT + 0.45f, 56, BELT + 0.03f, 62, BELT + 0.03f, 92, OPEN);
	}

	/** The metal under it: half its length and its width, and how thick it is; null once it has become a piece. */
	public static Vector3f metal(Size size, SuitPiece piece, float t) {
		if (t >= DRAWN || t <= 0f) return null;
		Form form = size.of(piece);
		float flat = 0.5f * ease(t, 24f, 27f) + 0.25f * ease(t, 39.5f, 42f) + 0.25f * ease(t, 54.5f, 56.5f);
		float thick = t < 24f ? 0.17f : Math.min(0.17f - 0.07f * ease(t, 24f, 26f) - 0.04f * ease(t, 39f, 41f) - 0.03f * ease(t, 54f, 56f), press(t) - BELT);
		return new Vector3f(0.2f + (form.halfX * PIXEL - 0.2f) * flat, thick, 0.14f + (form.halfZ * PIXEL - 0.14f) * flat);
	}

	/** The press draws it up out of the flat metal, which clings to it. */
	public static float drawn(Size size, SuitPiece piece, float t) {
		Form form = size.of(piece);
		return Math.max(0.02f, Math.min(1f, (press(t) - BELT) / ((form.top - form.low) * PIXEL + 0.12f)));
	}

	/** 1 while it glows, 0 once it has cooled. */
	public static float heat(float t) {
		return 1f - ease(t, 66f, 132f);
	}

	// ------------------------------------------------------------------------------------------------ the piece

	/** How far the turning disc is out of the belt, 0 to 1. */
	public static float disc(float t) {
		return ease(t, 123f, 127f) * (1f - ease(t, 276f, 280f));
	}

	/** What the disc has turned it by, in radians. */
	public static float turn(Size size, float t) {
		return (float) Math.toRadians(size.turn) * keys(t, 127, 0, 138, 1, 194, 1, 212, -1, 265, -1, 276, 0);
	}

	/** From where somebody standing at the origin would have it on, to where it is. */
	public static Matrix4f place(Size size, SuitPiece piece, float t) {
		Form form = size.of(piece);
		float low = form.low * PIXEL;
		if (t < HELD) {
			Matrix4f at = new Matrix4f().translation(along(t), BELT + RISES * disc(t), 0f).rotateY(turn(size, t));
			return at.scale(1f, drawn(size, piece, t), 1f).translate(0f, -low, 0f);
		}
		return new Matrix4f().translation(carried(t), height(form, t), 0f);
	}

	private static float carried(float t) {
		return WORK + (STAND - WORK) * ease(t, 350f, 366f);
	}

	private static float height(Form form, float t) {
		float seat = BELT - form.low * PIXEL, over = Math.max(seat + 0.06f, FEET + form.lift);
		return seat + (over - seat) * ease(t, 341f, 352f) + (FEET - over) * ease(t, 363f, PLACED);
	}

	/** Worn by nobody, on the stand. */
	public static Matrix4f stand() {
		return new Matrix4f().translation(STAND, FEET, 0f);
	}

	/** 1 while the plates of that touch are held out, 0 once the tool has shut them. Under the press they are close to the shell yet. */
	public static float open(int touch, float t) {
		return (0.3f + 0.7f * ease(t, 104f, 124f)) * PlateSequence.slam((t - AT[touch] + SHUTS * 0.7f) / SHUTS);
	}

	/** What is beyond that along x is painted. */
	public static float painted(float t) {
		return t < 278f ? Float.MAX_VALUE : t >= PAINTED ? -Float.MAX_VALUE : gate(t);
	}

	/** Its lamps: they flicker as they come up. */
	public static float lamps(float t) {
		float up = ease(t, 304f, 318f);
		return up <= 0f || up >= 1f ? up : up * (0.6f + 0.4f * (float) Math.sin(t * 2.6f));
	}

	// ------------------------------------------------------------------------------------------------ the gate, the hoist, the stand

	/** Where the gate that paints is: it goes over the piece and comes back. */
	public static float gate(float t) {
		return keys(t, 278, GATE, PAINTED, -GATE, 306, -GATE, 324, GATE);
	}

	/** Where the hoist is under its beam. */
	public static float hoist(float t) {
		return t < 345f ? STAND + (WORK - STAND) * ease(t, 312f, 332f) : carried(t);
	}

	/** Height of the under side of what it holds pieces with. */
	public static float magnet(Size size, SuitPiece piece, float t) {
		Form form = size.of(piece);
		float up = BEAM - 0.18f, top = form.top * PIXEL;
		if (t < HELD) return up + (BELT - form.low * PIXEL + top - up) * ease(t, 327f, 338f);
		return height(form, t) + top + (up - FEET - top) * ease(t, PLACED + 1f, 398f);
	}

	/** 1 while it holds something. */
	public static float holds(float t) {
		return ease(t, 336f, HELD) * (1f - ease(t, PLACED, PLACED + 2f));
	}

	/** Height of the post of the stand, inside what it already carries. @param pieces how many */
	public static float post(int pieces) {
		return FEET + new float[]{0.03f, 0.45f, 0.82f, 1.34f, 1.34f}[pieces];
	}

	public static float post(SuitPiece piece, float t) {
		int before = piece.ordinal();
		return post(before) + (post(before + 1) - post(before)) * ease(t, PLACED, 396f);
	}

	// ------------------------------------------------------------------------------------------------ the arms

	/** Which arm does that. */
	public static int arm(int touch) {
		return BY[touch];
	}

	/** When its tool is on it. */
	public static float at(int touch) {
		return AT[touch];
	}

	/** Mirrors what is said of the arm of the press for the other. */
	private static Vector3f sided(int arm, float x, float y, float z) {
		return new Vector3f(arm == 0 ? x : -x, y, z);
	}

	/** From what it touches back to the wrist: down in front of the piece, down behind it, or from its side. */
	private static Vector3f back(Form form, int touch) {
		int arm = BY[touch];
		float z = form.touches[touch][2] / form.halfZ;
		return (z < -0.6f ? sided(arm, 1.476f, 0.263f, -1.157f) : z > 0.6f ? sided(arm, 0.195f, 0.506f, 0.257f) : sided(arm, 0.425f, 0.933f, 0.142f)).normalize();
	}

	private static Vector3f touch(Size size, SuitPiece piece, int touch, float t) {
		float[] at = size.of(piece).touches[touch];
		return place(size, piece, t).transformPosition(new Vector3f(at[0], at[1], at[2]).mul(PIXEL));
	}

	public static Arm arm(Size size, SuitPiece piece, int arm, float t) {
		Vector3f waits = sided(arm, 0.074f, RAIL_Y + 0.184f, RAIL_Z), folded = sided(arm, 0.632f, -0.519f, 0f).normalize();
		float out = ease(t, 120f, 139f) * (1f - ease(t, SHUT, 281f));
		if (out == 0f) return new Arm(reach(arm, waits, folded), 0f);
		Vector3f tip = null, back = null;
		float off = 1f, hop = 0f;
		int last = -1;
		for (int i = 0; i < TOUCHES; i++) {
			if (BY[i] != arm) continue;
			if (last < 0) {
				tip = touch(size, piece, i, t);
				back = back(size.of(piece), i);
			} else {
				float goes = ease(t, AT[last] + STAYS + 2f, AT[i] - 2f);
				tip.lerp(touch(size, piece, i, t), goes);
				back.lerp(back(size.of(piece), i), goes);
				hop = Math.max(hop, (float) Math.sin(Math.PI * goes));
			}
			off = Math.min(off, Math.max(1f - ease(t, AT[i] - 3f, AT[i]), ease(t, AT[i] + STAYS, AT[i] + STAYS + 3f)));
			last = i;
		}
		tip.add(new Vector3f(back.normalize()).mul(0.199f * off + 0.1025f * hop));
		// Up before it goes over the piece, and up again as it leaves it.
		tip = new Vector3f(waits).lerp(tip, out).add(sided(arm, -0.046f, t > SHUT ? 0.56f : 0.49f, -0.07f).mul((float) Math.sin(Math.PI * out)));
		return new Arm(reach(arm, tip, folded.lerp(back, out)), 1f - off);
	}

	/** Its elbow goes up, and no further back than the machine itself: aside then, away from the other arm. */
	private static WorkshopArm reach(int arm, Vector3f tip, Vector3f back) {
		Vector3f foot = sided(arm, RAIL_X, RAIL_Y, RAIL_Z), along = new Vector3f(back).normalize(ARM.hand()).add(tip).sub(foot), up = sided(arm, 0.33f, 1f, 0.12f);
		float far = Math.min(along.length(), ARM.upper() + ARM.fore()), middle = RAIL_Z + along.normalize().z * far / 2f, bend = (float) Math.sqrt(Math.max(0f, ARM.upper() * ARM.upper() - far * far / 4f));
		up.sub(new Vector3f(along).mul(along.dot(up))).normalize();
		if (middle + bend * up.z <= BEHIND) return WorkshopArm.reach(ARM, foot, tip, back, up);
		Vector3f aside = new Vector3f(along).cross(up);
		if (aside.x > 0f != (arm == 0)) aside.negate();
		float low = 0f, high = (float) Math.PI / 2f;
		for (int i = 0; i < 24; i++) {
			float turn = (low + high) / 2f;
			if (middle + bend * (up.z * (float) Math.cos(turn) + aside.z * (float) Math.sin(turn)) > BEHIND) low = turn;
			else high = turn;
		}
		return WorkshopArm.reach(ARM, foot, tip, back, up.mul((float) Math.cos(high)).add(aside.mul((float) Math.sin(high))));
	}

	// ------------------------------------------------------------------------------------------------ between two moments

	/** From one value to the next, stopping at each. */
	private static float keys(float t, float... keys) {
		for (int i = 0; i < keys.length; i += 2) {
			if (t < keys[i]) return i == 0 ? keys[1] : keys[i - 1] + (keys[i + 1] - keys[i - 1]) * ease(t, keys[i - 2], keys[i]);
		}
		return keys[keys.length - 1];
	}

	private static float ease(float t, float from, float to) {
		return PlatformRig.ease(t, from, to);
	}
}
