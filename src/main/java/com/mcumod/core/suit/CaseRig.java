package com.mcumod.core.suit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The plates of the Mark V and of its suitcase, and where each of them is at any moment of {@link CaseSequence}. They only ever turn on a hinge
 * and slide: none grows. Those of a limb are folded one over the other and tip over in turn, each on the edge of the one before; those of the
 * torso slide round it from under the case, whose own walls roll away behind the breastplate. At the end every plate is exactly where the
 * closed model has it. In pixels, y down, the front towards -z, in the space of its limb. No Minecraft types, unit-tested.
 */
public final class CaseRig {

	/** Where each limb hangs from, on a body that stands straight. */
	public enum Limb {
		HEAD(0f, 0f), BODY(0f, 0f), RIGHT_ARM(-5f, 2f), LEFT_ARM(5f, 2f), RIGHT_LEG(-1.9f, 12f), LEFT_LEG(1.9f, 12f),
		/** Around its middle, as it is worn on the chest: its handle up. */
		CASE(0f, 0f);

		public final float x, y;

		Limb(float x, float y) {
			this.x = x;
			this.y = y;
		}
	}

	/** Which way a plate looks. */
	public enum Side {
		FRONT(0, 0, -1), BACK(0, 0, 1), RIGHT(-1, 0, 0), LEFT(1, 0, 0), TOP(0, -1, 0), BOTTOM(0, 1, 0);

		public final int x, y, z;

		Side(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}

		private Vector3f out() {
			return new Vector3f(x, y, z);
		}
	}

	/** Moves a plate from where the closed model has it to where it is then. */
	private interface Motion {
		void at(float t, Matrix4f place);
	}

	/** Part of one side of a limb: what of the closed model it is made of, and how it gets there. */
	public static final class Plate {

		/** Null for those of the case. */
		public final SuitPiece piece;
		public final Limb limb;
		public final Side side;
		/** What it takes of that side: x, y, z from, x, y, z to. */
		public final float[] region;
		/** When it begins to move, and when it is in its place for good. */
		public final float begins, shut;
		private final Plate parent;
		private final Motion motion;
		/** It is only drawn between these two: something else hides it before and after. */
		private float shows, gone = NEVER;

		private Plate(SuitPiece piece, Limb limb, Side side, float[] region, Plate parent, float begins, float shut, Motion motion) {
			this.piece = piece;
			this.limb = limb;
			this.side = side;
			this.region = region;
			this.parent = parent;
			this.begins = begins;
			this.shut = shut;
			this.motion = motion;
			// Folded on another one, it is between two others for as long as that one does not move.
			shows = parent == null ? begins : Math.max(parent.shows, parent.begins);
			ALL.add(this);
		}

		private Plate shows(float t) {
			shows = t;
			return this;
		}

		public boolean isSeen(float t) {
			return t >= shows && t < gone;
		}

		/** From where the closed model has it to where it is, both in the space of its limb. */
		public Matrix4f place(float t) {
			Matrix4f place = new Matrix4f();
			if (parent != null && !parent.isHome(t)) {
				float x = parent.limb.x - limb.x, y = parent.limb.y - limb.y;
				place.translation(x, y, 0f).mul(parent.place(t)).translate(-x, -y, 0f);
			}
			if (t < shut || limb == Limb.CASE) motion.at(t, place);
			return place;
		}

		/** Nothing moves it any more, nor what it is folded on. */
		public boolean isHome(float t) {
			return limb != Limb.CASE && t >= shut && (parent == null || parent.isHome(t));
		}
	}

	private static final List<Plate> ALL = new ArrayList<>();
	/** No limit, and never. */
	private static final float ANY = 1000f, NEVER = 1000f;
	private static final float HALF_TURN = (float) Math.PI, FLAT = HALF_TURN / 2;

	/** The case: half its size, and how deep behind it its walls roll. */
	public static final float WIDE = 5.95f, TALL = 4.25f, DEEP = 1.7f;
	/** Where its middle is once on the chest. */
	public static final Vector3f WORN = new Vector3f(0f, 4.25f, -4.3f);

	// ------------------------------------------------------------------------------------------------ the beat

	/** How many plates are heard before the visor. */
	public static final int CLICKS = 16;

	/** When the plates shut, one after the other and ever faster. */
	public static float beat(float i) {
		return CaseSequence.UNFOLD + 1f + 2.5f * i - 0.047f * i * i;
	}

	/** Beats a plate takes to tip over. */
	private static final float TIPS = 1.7f;

	// ------------------------------------------------------------------------------------------------ how they move

	/** On that hinge, as it is wide open. @param along from the hinge into the plate @param turn towards the outside, radians */
	private static Motion hinge(Vector3f at, Vector3f along, Side side, float turn, float from, float to) {
		Vector3f out = side.out(), axis = along.cross(out, new Vector3f());
		return (t, place) -> {
			float open = 1f - tip(t, from, to), lift = 0.25f * Math.min(1f, open * 5f);
			place.translate(out.x * lift, out.y * lift, out.z * lift).translate(at).rotate(turn * open, axis).translate(-at.x, -at.y, -at.z);
		};
	}

	/** Slowly at first, then it falls. */
	private static float tip(float t, float from, float to) {
		float x = Math.clamp((t - from) / (to - from), 0f, 1f);
		return x * x * (1.5f - 0.5f * x);
	}

	private static Motion slide(float x, float y, float z, float from, float to) {
		return (t, place) -> {
			float left = 1f - CaseSequence.ease(t, from, to);
			place.translate(x * left, y * left, z * left);
		};
	}

	/** A plate that goes along straight lines and over the corners between them, in one plane: always as long, it turns on each corner. */
	private static final class Track {
		private final float[] a, b;
		private final float[] angle, length;
		private final boolean across;
		private final float half;

		/** @param across around the body, in x and z, or else over it, in y and z; then the points it goes through */
		private Track(boolean across, float half, float... points) {
			this.across = across;
			this.half = half;
			int n = points.length / 2;
			a = new float[n];
			b = new float[n];
			for (int i = 0; i < n; i++) {
				a[i] = points[2 * i];
				b[i] = points[2 * i + 1];
			}
			angle = new float[n - 1];
			length = new float[n - 1];
			for (int i = 0; i + 1 < n; i++) {
				length[i] = (float) Math.hypot(a[i + 1] - a[i], b[i + 1] - b[i]);
				angle[i] = (float) Math.atan2(b[i + 1] - b[i], a[i + 1] - a[i]);
				if (i > 0) while (angle[i] - angle[i - 1] > Math.PI) angle[i] -= 2 * HALF_TURN;
				if (i > 0) while (angle[i] - angle[i - 1] < -Math.PI) angle[i] += 2 * HALF_TURN;
			}
		}

		private float total() {
			float all = 0f;
			for (float l : length) all += l;
			return all;
		}

		/** The middle of the plate and its angle, that far along. */
		private float[] at(float s) {
			float before = 0f;
			for (int i = 0; i < length.length; i++) {
				boolean last = i == length.length - 1;
				if (!last && s > before + length[i] + half) {
					before += length[i];
					continue;
				}
				float past = s - before - length[i];
				if (last || past <= -half) return new float[]{a[i] + (float) Math.cos(angle[i]) * (s - before), b[i] + (float) Math.sin(angle[i]) * (s - before), angle[i]};
				float turned = angle[i] + (angle[i + 1] - angle[i]) * (past + half) / (2f * half);
				return new float[]{a[i + 1] + (float) Math.cos(turned) * past, b[i + 1] + (float) Math.sin(turned) * past, turned};
			}
			throw new IllegalStateException();
		}

		/** @param home how far along the closed model has it @param lift off that line, to the outside */
		private void place(float s, float home, float lift, Matrix4f place) {
			float[] now = at(s), then = at(home);
			// To the left of the way it goes, or to the right.
			float side = angle[angle.length - 1] > angle[0] ? 1f : -1f, outA = (float) Math.sin(now[2]) * side * lift, outB = -(float) Math.cos(now[2]) * side * lift;
			float turn = now[2] - then[2];
			if (across) place.translate(now[0] + outA, 0f, now[1] + outB).rotateY(-turn).translate(-then[0], 0f, -then[1]);
			else place.translate(0f, now[0] + outA, now[1] + outB).rotateX(turn).translate(0f, -then[0], -then[1]);
		}

		/** From the beginning to the end, where it is home. */
		private Motion along(float from, float to) {
			float end = total();
			return (t, place) -> {
				float s = half + (end - half) * CaseSequence.ease(t, from, to);
				place(s, end, 0.3f * Math.min(1f, (end - s) / 1.5f), place);
			};
		}
	}

	private static float[] box(float x0, float y0, float z0, float x1, float y1, float z1) {
		return new float[]{x0, y0, z0, x1, y1, z1};
	}

	private static float[] rows(float from, float to) {
		return box(-ANY, from, -ANY, ANY, to, ANY);
	}

	/** The right half of these rows, or the left one. */
	private static float[] half(int side, float from, float to) {
		return box(side < 0 ? -ANY : 0f, from, -ANY, side < 0 ? 0f : ANY, to, ANY);
	}

	private static Side side(int x) {
		return x < 0 ? Side.RIGHT : Side.LEFT;
	}

	/** Tips over from the plate it is folded on. @param along from their common edge @param to the beat it shuts on */
	private static Plate fold(SuitPiece piece, Limb limb, Side side, float[] region, Plate parent, Vector3f edge, Vector3f along, float turn, float to) {
		float begins = beat(to - TIPS), shut = beat(to);
		return new Plate(piece, limb, side, region, parent, begins, shut, hinge(edge, along, side, turn, begins, shut));
	}

	/** Comes along with that one. */
	private static Plate ride(SuitPiece piece, Limb limb, Side side, float[] region, Plate parent) {
		return new Plate(piece, limb, side, region, parent, parent.begins, parent.shut, (t, place) -> {
		}).shows(parent.shows);
	}

	/** Never moves, and is hidden until then. */
	private static Plate still(SuitPiece piece, Limb limb, Side side, float[] region, float shows) {
		return new Plate(piece, limb, side, region, null, shows, shows, (t, place) -> {
		});
	}

	private static Plate slide(SuitPiece piece, Limb limb, Side side, float[] region, float x, float y, float z, float from, float to) {
		return new Plate(piece, limb, side, region, null, from, to, slide(x, y, z, from, to));
	}

	private static Vector3f v(float x, float y, float z) {
		return new Vector3f(x, y, z);
	}

	private static final Vector3f DOWN = v(0f, 1f, 0f), UP = v(0f, -1f, 0f);
	/** The four sides of a limb. */
	private static final Side[] AROUND = {Side.FRONT, Side.BACK, Side.RIGHT, Side.LEFT};

	// ------------------------------------------------------------------------------------------------ from the chest

	/** Rows of the torso. */
	private static final float BREAST = 4.2f, WAIST = 8.4f, BELT = 10.35f;

	private static void torso() {
		SuitPiece chest = SuitPiece.CHEST;
		Limb body = Limb.BODY;
		float starts = CaseSequence.UNFOLD + 0.5f;
		Plate front = still(chest, body, Side.FRONT, rows(-ANY, WAIST), CaseSequence.CLAMP);
		Plate waist = fold(chest, body, Side.FRONT, rows(WAIST, BELT), front, v(0f, WAIST, -2.5f), DOWN, HALF_TURN, 4f);
		fold(chest, body, Side.FRONT, rows(BELT, ANY), waist, v(0f, BELT, -2.5f), DOWN, HALF_TURN, 5f);
		still(chest, body, Side.BOTTOM, rows(-ANY, ANY), beat(5f));
		for (int s = -1; s <= 1; s += 2) {
			Side side = side(s);
			float x = s * 4.45f;
			// Round the flanks, over the shoulders, then down to the hips.
			Track flank = new Track(true, 2.5f, -s * 0.6f, -2.5f, x, -2.5f, x, 0f), round = new Track(true, 2.225f, 0f, -2.5f, x, -2.5f, x, 2.5f, s * 2.225f, 2.5f);
			Track over = new Track(false, 2.25f, 4.5f, -2.5f, -0.3f, -2.5f, -0.3f, 2.5f, 1.95f, 2.5f), top = new Track(false, 2.5f, 4.8f, -2.5f, -0.3f, -2.5f, -0.3f, 0f);
			new Plate(chest, body, side, rows(-ANY, BREAST), null, starts, beat(2.3f), flank.along(starts, beat(2.3f)));
			Plate low = new Plate(chest, body, side, rows(BREAST, WAIST), null, starts, beat(2f), flank.along(starts, beat(2f)));
			Plate back = new Plate(chest, body, Side.BACK, half(s, BREAST, WAIST), null, starts, beat(3f), round.along(starts, beat(3f)));
			Plate blade = new Plate(chest, body, Side.BACK, half(s, -ANY, BREAST), null, starts, beat(3.3f), over.along(starts, beat(3.3f)));
			new Plate(chest, body, Side.TOP, half(s, -ANY, ANY), null, starts, beat(2.6f), top.along(starts, beat(2.6f)));
			waist = fold(chest, body, side, rows(WAIST, BELT), low, v(x, WAIST, 0f), DOWN, HALF_TURN, 4.1f);
			fold(chest, body, side, rows(BELT, ANY), waist, v(x, BELT, 0f), DOWN, HALF_TURN, 5.1f);
			waist = fold(chest, body, Side.BACK, half(s, WAIST, BELT), back, v(0f, WAIST, 2.5f), DOWN, HALF_TURN, 4.6f);
			fold(chest, body, Side.BACK, half(s, BELT, ANY), waist, v(0f, BELT, 2.5f), DOWN, HALF_TURN, 5.6f);
			COLLAR[s < 0 ? 0 : 1] = blade;
		}
	}

	/** The plates of the back the helmet is folded on. */
	private static final Plate[] COLLAR = new Plate[2];

	private static void arm(int s) {
		SuitPiece chest = SuitPiece.CHEST;
		Limb arm = s < 0 ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
		float[] rows = {-ANY, 0.8f, 4f, 7.2f, ANY}, beats = {2.4f, 3.9f, 5.6f, 7.2f};
		for (Side side : AROUND) {
			float late = side == side(s) ? 0f : side == side(-s) ? 0.4f : 0.2f;
			// Out of the shoulder, then one row after the other down to the fist.
			Plate plate = slide(chest, arm, side, rows(-ANY, rows[1]), 0f, -4.8f, 0f, beat(0.4f), beat(beats[0]));
			if (late == 0f) ride(chest, arm, Side.TOP, rows(-ANY, ANY), plate);
			for (int i = 1; i < 4; i++) plate = fold(chest, arm, side, rows(rows[i], rows[i + 1]), plate, v(s + side.x * 2.35f, rows[i], side.z * 2.35f), DOWN, HALF_TURN, beats[i] + late);
			if (side == Side.FRONT) fold(chest, arm, Side.BOTTOM, rows(-ANY, ANY), plate, v(s, 10.35f, -2.35f), v(0f, 0f, 1f), 3 * FLAT, 9f);
		}
	}

	// ------------------------------------------------------------------------------------------------ from the foot

	/** Rows of a leg, from the ground up; and where the hips begin: above, there is nothing of the closed model to see. */
	private static final float ANKLE = 9.2f, SHIN = 6.4f, KNEE = 3.2f, HIPS = 9f, CUFF = 6f;

	/** The boot closes on the foot that is in the case, then the leg goes up to the hips, across, and down to the other boot. */
	private static void legs() {
		SuitPiece boots = SuitPiece.BOOTS, legs = SuitPiece.LEGS;
		Limb right = Limb.RIGHT_LEG, left = Limb.LEFT_LEG, body = Limb.BODY;
		float step = CaseSequence.STEP;
		slide(boots, right, Side.BOTTOM, rows(-ANY, ANY), 0f, 0.5f, 0f, step, step + 1f);
		Plate[] up = new Plate[Side.values().length], hips = new Plate[Side.values().length], down = new Plate[Side.values().length];
		for (Side side : AROUND) {
			int i = side.ordinal();
			Vector3f edge = v(side.x * 2.4f, 12f, side.z * 2.4f);
			Motion out = slide(-side.x * 2.7f, 0.1f, -side.z * 2.7f, step, step + 1.8f), rises = hinge(edge, UP, side, FLAT, step + 1.2f, step + 3.6f);
			Plate foot = new Plate(boots, right, side, rows(ANKLE, ANY), null, step, step + 3.6f, (t, place) -> {
				out.at(t, place);
				rises.at(t, place);
			});
			float ankle = step + 3f, shut = step + 5.6f;
			Plate boot = new Plate(boots, right, side, rows(CUFF, ANKLE), foot, ankle, shut, hinge(v(side.x * 2.4f, ANKLE, side.z * 2.4f), UP, side, HALF_TURN, ankle, shut));
			still(legs, right, side, rows(SHIN, ANY), shut);
			if (side == Side.LEFT) { // there is no room between the legs: these slide up
				slide(legs, right, side, rows(KNEE, SHIN), 0f, 3.2f, 0f, beat(-0.6f), beat(1f));
				slide(legs, right, side, rows(-ANY, KNEE), 0f, 3.2f, 0f, beat(0.5f), beat(2f));
				continue;
			}
			Plate knee = fold(legs, right, side, rows(KNEE, SHIN), boot, v(side.x * 2.25f, SHIN, side.z * 2.25f), UP, HALF_TURN, 1f);
			up[i] = fold(legs, right, side, rows(-ANY, KNEE), knee, v(side.x * 2.25f, KNEE, side.z * 2.25f), UP, HALF_TURN, 2f);
			hips[i] = fold(legs, body, side, side == Side.RIGHT ? rows(HIPS, ANY) : half(-1, HIPS, ANY), up[i], v(side.x * 4.3f, 12.3f, side.z * 2.3f), UP, HALF_TURN, 3.1f);
		}
		ride(legs, right, Side.TOP, rows(-ANY, ANY), up[Side.RIGHT.ordinal()]);
		still(legs, right, Side.BOTTOM, rows(-ANY, ANY), step + 6f);
		for (Side side : new Side[]{Side.FRONT, Side.BACK}) down[side.ordinal()] = fold(legs, body, side, half(1, HIPS, ANY), hips[side.ordinal()], v(0f, 0f, side.z * 2.3f), v(1f, 0f, 0f), HALF_TURN, 4.2f);
		down[Side.LEFT.ordinal()] = fold(legs, body, Side.LEFT, rows(HIPS, ANY), down[Side.FRONT.ordinal()], v(4.3f, 0f, -2.3f), v(0f, 0f, 1f), 3 * FLAT, 5.3f);
		still(legs, body, Side.BOTTOM, rows(-ANY, ANY), beat(5.3f));
		for (Side side : AROUND) {
			if (side == Side.RIGHT) { // between the legs again
				slide(legs, left, side, rows(-ANY, KNEE), 0f, -3.4f, 0f, beat(4.4f), beat(6.3f));
				slide(legs, left, side, rows(KNEE, SHIN), 0f, -3.2f, 0f, beat(6f), beat(7.3f));
				slide(legs, left, side, rows(SHIN, ANY), 0f, -5.9f, 0f, beat(6.6f), beat(8.3f));
				slide(boots, left, side, rows(CUFF, ANKLE), 0f, -2.8f, 0f, beat(8.3f), beat(9.3f));
				slide(boots, left, side, rows(ANKLE, ANY), 0f, -2.8f, 0f, beat(9.3f), beat(10.3f));
				continue;
			}
			Plate thigh = fold(legs, left, side, rows(-ANY, KNEE), down[side.ordinal()], v(side.x * 2.25f, -0.25f, side.z * 2.25f), DOWN, HALF_TURN, side == Side.LEFT ? 6.4f : 6f);
			Plate knee = fold(legs, left, side, rows(KNEE, SHIN), thigh, v(side.x * 2.25f, KNEE, side.z * 2.25f), DOWN, HALF_TURN, side == Side.LEFT ? 7.3f : 7f);
			Plate shin = fold(legs, left, side, rows(SHIN, ANY), knee, v(side.x * 2.25f, SHIN, side.z * 2.25f), DOWN, HALF_TURN, 8.2f);
			Plate boot = fold(boots, left, side, rows(CUFF, ANKLE), knee, v(side.x * 2.4f, SHIN, side.z * 2.4f), DOWN, HALF_TURN, 9.2f).shows(shin.begins);
			Plate foot = fold(boots, left, side, rows(ANKLE, ANY), boot, v(side.x * 2.4f, ANKLE, side.z * 2.4f), DOWN, HALF_TURN, 10.2f);
			// Under the foot, from the inside: there is the ground.
			if (side == Side.FRONT) fold(boots, left, Side.BOTTOM, rows(-ANY, ANY), foot, v(0f, 12.02f, -2.4f), v(0f, 0f, 1f), -FLAT, 10.7f);
		}
		still(legs, left, Side.TOP, rows(-ANY, ANY), beat(6.4f));
		still(legs, left, Side.BOTTOM, rows(-ANY, ANY), beat(8.4f));
	}

	// ------------------------------------------------------------------------------------------------ the helmet

	/** What the visor turns around, how far it comes round from the collar, and how far up it waits, radians. */
	private static final float EARS = -4.2f, BEHIND = 3 * FLAT, WAITS = 1.35f;

	private static Plate mask;

	/** What shuts over the face. */
	public static Plate mask() {
		return mask;
	}

	/** How far the visor is turned away from the face. */
	public static float visor(float t) {
		if (t >= CaseSequence.VISOR) return WAITS * PlateSequence.slam((t - CaseSequence.VISOR) / PlateSequence.SHUT);
		return WAITS + (BEHIND - WAITS) * (1f - CaseSequence.ease(t, beat(12f), beat(15.4f)));
	}

	private static void helmet() {
		SuitPiece helmet = SuitPiece.HELMET;
		Limb head = Limb.HEAD;
		Plate nape = null;
		float[] beats = {11f, 12.4f, 13.8f};
		for (int half = -1; half <= 1; half += 2) for (Side side : half < 0 ? new Side[]{Side.BACK, Side.RIGHT} : new Side[]{Side.BACK, Side.LEFT}) {
			boolean back = side == Side.BACK;
			Vector3f edge = v(side.x * 4.45f, 0.45f, side.z * 4.5f);
			float begins = beat(beats[0] - TIPS), shut = beat(beats[0]);
			Motion rises = hinge(edge, UP, side, HALF_TURN, begins, shut);
			// Flat on the back until then, closer to it than the head is.
			Plate plate = new Plate(helmet, head, side, back ? half(half, -2.5f, ANY) : rows(-2.5f, ANY), back ? COLLAR[half < 0 ? 0 : 1] : null, begins, shut, (t, place) -> {
				float open = 1f - tip(t, begins, shut);
				if (back) place.translate(0f, 0f, -1.2f * open);
				else place.translate(-side.x * (1f - CaseSequence.ease(t, begins - 1.5f, begins + 0.5f)), 0f, 0f); // out of the collar
				rises.at(t, place);
			}).shows(back ? beat(1.4f) : begins - 1.5f);
			for (int i = 1; i < 3; i++) {
				float from = i == 1 ? -5.5f : -ANY, to = i == 1 ? -2.5f : -5.5f;
				plate = fold(helmet, head, side, back ? half(half, from, to) : rows(from, to), plate, v(side.x * 4.45f, to, side.z * 4.5f), UP, HALF_TURN, beats[i]);
			}
			if (back) nape = plate;
		}
		Plate crown = fold(helmet, head, Side.TOP, box(-ANY, -ANY, 0f, ANY, ANY, ANY), nape, v(0f, -8.45f, 4.5f), v(0f, 0f, -1f), 3 * FLAT, 15f);
		fold(helmet, head, Side.TOP, box(-ANY, -ANY, -ANY, ANY, ANY, 0f), crown, v(0f, -8.45f, 0f), v(0f, 0f, -1f), HALF_TURN, 16f);
		still(helmet, head, Side.BOTTOM, rows(-ANY, ANY), beat(16f));
		float begins = beat(11.5f), shut = beat(13f);
		new Plate(helmet, head, Side.FRONT, rows(-0.8f, ANY), null, begins, shut, hinge(v(0f, 0.45f, -4.5f), UP, Side.FRONT, HALF_TURN * 0.9f, begins, shut));
		mask = new Plate(helmet, head, Side.FRONT, rows(-ANY, -0.8f), null, beat(12f), CaseSequence.VISOR + PlateSequence.SHUT, (t, place) -> {
			float turn = visor(t), clear = 1.1f * Math.min(1f, turn / WAITS);
			place.translate(0f, EARS, 0f).rotateX(-turn).translate(0f, -EARS, -clear);
		});
	}

	// ------------------------------------------------------------------------------------------------ the case

	/** How far its back parts for the foot, and its front to let go of the boot. */
	private static float hole(float t, boolean front) {
		return 2.75f * (front ? CaseSequence.ease(t, CaseSequence.GRIP - 2.2f, CaseSequence.GRIP - 0.6f) - CaseSequence.ease(t, CaseSequence.GRIP + 1f, CaseSequence.GRIP + 2.6f)
				: CaseSequence.ease(t, 7f, 9.4f) - CaseSequence.ease(t, CaseSequence.GRIP, CaseSequence.GRIP + 2.5f));
	}

	private static Plate wall(Side side, float[] region, Motion motion) {
		Plate wall = new Plate(null, Limb.CASE, side, region, null, 0f, CaseSequence.LENGTH, motion);
		wall.gone = CaseSequence.UNFOLD + 9f;
		return wall;
	}

	private static void suitcase() {
		float clamp = CaseSequence.CLAMP, unfold = CaseSequence.UNFOLD;
		wall(Side.TOP, rows(-ANY, -TALL - 0.05f), sinks(0f, 2.9f, 4f, clamp - 0.3f, clamp + 1.5f)); // its handle
		for (int s = -1; s <= 1; s += 2) {
			int way = s;
			// The front rolls up over the sides and in behind the breastplate; the back parts for the foot.
			Track front = new Track(true, 0.99f, 0f, -DEEP, s * WIDE, -DEEP, s * WIDE, DEEP + 0.22f, -s * 9f, DEEP + 0.22f);
			Track sides = new Track(true, 0.85f, 0f, -DEEP, s * WIDE, -DEEP, s * WIDE, DEEP + 0.22f, -s * 9f, DEEP + 0.22f);
			Track back = new Track(true, 0.99f, 0f, DEEP, s * (WIDE + 0.25f), DEEP, s * (WIDE + 0.25f), -DEEP - 0.25f, -s * 9f, -DEEP - 0.25f);
			for (int i = 0; i < 3; i++) {
				float home = 0.99f + 1.983f * i, from = i * 1.983f, to = i == 2 ? ANY : from + 1.983f;
				float[] strip = box(s < 0 ? -to : from, -ANY, -ANY, s < 0 ? -from : to, ANY, -DEEP + 0.05f), behind = box(strip[0], -ANY, DEEP - 0.05f, strip[3], ANY, ANY);
				wall(Side.FRONT, strip, rolls(front, home));
				Motion sinks = sinks(-way * 1.6f, 0f, 0.9f, clamp, clamp + 1.2f);
				wall(Side.BACK, behind, (t, place) -> {
					sinks.at(t, place);
					back.place(home + hole(t, false), home, 0f, place);
				});
			}
			for (int i = 0; i < 2; i++) wall(side(s), box(-ANY, -ANY, i == 0 ? -ANY : 0f, ANY, ANY, i == 0 ? 0f : ANY), rolls(sides, WIDE + DEEP * (0.5f + i)));
			for (Side side : new Side[]{Side.TOP, Side.BOTTOM}) wall(side, half(s, side == Side.TOP ? -TALL - 0.05f : -ANY, ANY), sinks(-way * 1.6f, side == Side.TOP ? 0.6f : -0.3f, 4.2f, unfold + 1f, unfold + 5f));
			// What it is lined with.
			wall(Side.BACK, box(s < 0 ? -ANY : 0f, -ANY, -DEEP + 0.05f, s < 0 ? 0f : ANY, ANY, DEEP - 0.05f), sinks(-way * 1.6f, 0f, 3.6f, clamp, clamp + 1f));
		}
	}

	/** Until its last edge is behind the breastplate. */
	private static Motion rolls(Track track, float home) {
		return (t, place) -> track.place(Math.min(home + hole(t, true) + 12f * CaseSequence.ease(t, CaseSequence.UNFOLD, CaseSequence.UNFOLD + 6f), 18.7f), home, 0f, place);
	}

	/** From where it was into the body. */
	private static Motion sinks(float x, float y, float z, float from, float to) {
		return (t, place) -> {
			float in = CaseSequence.ease(t, from, to);
			place.translate(x * in, y * in, z * in);
		};
	}

	// ------------------------------------------------------------------------------------------------ all of them

	private static final float[] PLACES = new float[SuitPiece.values().length];

	static {
		torso();
		arm(-1);
		arm(1);
		legs();
		helmet();
		suitcase();
		for (Plate plate : ALL) if (plate.piece != null) PLACES[plate.piece.ordinal()] = Math.max(PLACES[plate.piece.ordinal()], plate.shut);
		PLACES[SuitPiece.HELMET.ordinal()] = CaseSequence.LOCK;
	}

	static float inPlace(SuitPiece piece) {
		return PLACES[piece.ordinal()];
	}

	public static List<Plate> plates() {
		return Collections.unmodifiableList(ALL);
	}

	/** How far the helmet follows the head rather than the collar it is folded on. */
	public static float followsHead(float t) {
		return CaseSequence.ease(t, beat(9.3f), beat(11f));
	}

	// ------------------------------------------------------------------------------------------------ the case as a whole

	/** On the ground, around the foot that will step in it; then where the hands take it. */
	private static final Vector3f GROUND = v(-1.9f, 24f - DEEP - 0.1f, -5.6f), LIFTED = v(-0.9f, 16.2f, -9.6f);

	/** How far the case is on its way from the foot to the chest. */
	private static float pull(float t) {
		float from = CaseSequence.GRIP - 1.5f, to = CaseSequence.CLAMP + 1.5f; // it is still fast when it hits
		return Math.min(1f, CaseSequence.ease(t, from, to) / CaseSequence.ease(CaseSequence.CLAMP, from, to));
	}

	/**
	 * Where the case is, around whoever puts it on.
	 *
	 * @param hand where they have it to begin with, or null when it comes from their back
	 * @param body how their torso is held: nothing for one that stands straight
	 */
	public static Matrix4f suitcase(float t, Matrix4f hand, Matrix4f body) {
		float down = CaseSequence.ease(t, 0f, CaseSequence.DOWN), lift = CaseSequence.ease(t, CaseSequence.STEP + 0.8f, CaseSequence.GRIP + 1.5f), pull = pull(t);
		Vector3f at = new Vector3f(GROUND).lerp(LIFTED, lift).lerp(WORN, pull);
		Quaternionf turned = new Quaternionf().rotationX(FLAT * (1f - 0.4f * lift) * (1f - pull));
		if (down < 1f) {
			Vector3f from = hand == null ? v(-3f, 9f, 5f) : hand.getTranslation(new Vector3f());
			Quaternionf was = hand == null ? new Quaternionf() : hand.getNormalizedRotation(new Quaternionf());
			at = from.lerp(at, down).add(-1.5f * (float) Math.sin(Math.PI * down), 0f, -2f * (float) Math.sin(Math.PI * down));
			turned = was.slerp(turned, down);
		}
		Matrix4f place = new Matrix4f().translationRotate(at, turned);
		if (pull <= 0f) return place;
		// The closer to the chest, the more it follows it.
		return new Matrix4f().translationRotate(body.getTranslation(new Vector3f()).mul(pull), new Quaternionf().slerp(body.getNormalizedRotation(new Quaternionf()), pull)).mul(place);
	}

	/** The angles of an arm that points there. @param shoulder where it hangs from */
	public static float[] aim(Vector3f shoulder, Vector3f at) {
		Vector3f to = at.sub(shoulder, new Vector3f()).normalize();
		return new float[]{-(float) Math.acos(Math.clamp(to.y, -1f, 1f)), (float) Math.atan2(-to.x, -to.z), 0f};
	}
}
