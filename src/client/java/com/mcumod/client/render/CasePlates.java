package com.mcumod.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mcumod.core.suit.CaseRig;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.CaseRig.Plate;
import com.mcumod.core.suit.CaseRig.Side;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Cuts the closed model of the Mark V, and that of its suitcase, into the plates of {@link CaseRig}. The very faces they have are shared out
 * with the pixels they had: once every plate is home, there is no telling it from the armour as it is worn. In pixels.
 */
final class CasePlates {

	/** What a face is painted with: the suit, its lamps, or the case, which is also what the plates are on their other side. */
	enum Look {
		SUIT, GLOW, CASE
	}

	/** Four corners, x, y, z, u, v each. */
	record Quad(float[][] at, Vector3f normal) {
	}

	interface Out {
		/** @param piece null for the case */
		void draw(Look look, SuitPiece piece, List<Quad> quads, Matrix4f at);
	}

	private static final int X = 0, Y = 1, Z = 2, U = 3, V = 4;
	/** How thick a plate is while it moves. */
	private static final float THICK = 0.35f;
	/** Pixels of the model for one unit of the case. */
	private static final float SCALE = 0.85f;
	/** What is lit on the texture of the suit, by the rows of its pixels, out of 64: the palms and the soles, then the eyes. */
	private static final float PALMS = 4f / 64f, EYES_FROM = 20f / 64f, EYES_TO = 21f / 64f;

	private final Map<Plate, List<Quad>> faces = new IdentityHashMap<>(), glows = new IdentityHashMap<>(), backs = new IdentityHashMap<>();

	CasePlates() {
		for (Plate plate : CaseRig.plates()) for (Map<Plate, List<Quad>> some : List.of(faces, glows, backs)) some.put(plate, new ArrayList<>());
		Map<SuitPiece, String> slots = new EnumMap<>(Map.of(SuitPiece.HELMET, "head", SuitPiece.CHEST, "chest", SuitPiece.LEGS, "legs", SuitPiece.BOOTS, "feet"));
		slots.forEach((piece, slot) -> suit(piece, SuitModelLoader.load("mark5", slot).bakeRoot()));
		suitcase(SuitModelLoader.read("/assets/mcu/models/item/mark5_case.json"));
	}

	/** @param pose where each limb is @param which of them are drawn */
	void draw(float t, Predicate<Plate> which, Function<Limb, Matrix4f> pose, Out out) {
		Map<Limb, Matrix4f> limbs = new EnumMap<>(Limb.class);
		for (Plate plate : CaseRig.plates()) {
			if (!plate.isSeen(t) || !which.test(plate)) continue;
			Matrix4f at = limbs.computeIfAbsent(plate.limb, pose).mul(plate.place(t), new Matrix4f());
			if (plate.piece == null) {
				out.draw(Look.CASE, null, faces.get(plate), at);
				continue;
			}
			out.draw(Look.SUIT, plate.piece, faces.get(plate), at);
			// Those of the hands and of the feet come on as they shut; the eyes have their own time.
			if (!glows.get(plate).isEmpty() && (plate.limb == Limb.HEAD || plate.isHome(t))) out.draw(Look.GLOW, plate.piece, glows.get(plate), at);
			if (!plate.isHome(t)) out.draw(Look.CASE, plate.piece, backs.get(plate), at);
		}
	}

	/** How long the sides of the faces of a plate are, for whoever checks that it keeps its size. */
	List<Quad> of(Plate plate) {
		return faces.get(plate);
	}

	// ------------------------------------------------------------------------------------------------ the suit

	private void suit(SuitPiece piece, ModelPart root) {
		for (Limb limb : Limb.values()) {
			if (limb == Limb.CASE) continue;
			ModelPart part = root.getChild(limb.name().toLowerCase(java.util.Locale.ROOT));
			for (int i = 0; part.hasChild("box" + i); i++) {
				List<Quad> box = new ArrayList<>();
				part.getChild("box" + i).visit(new PoseStack(), (pose, path, index, cube) -> {
					for (ModelPart.Polygon face : cube.polygons) {
						float[][] at = new float[4][];
						for (int k = 0; k < 4; k++) {
							ModelPart.Vertex v = face.vertices()[k];
							Vector3f p = pose.pose().transformPosition(new Vector3f(v.x(), v.y(), v.z()).div(16f)).mul(16f);
							at[k] = new float[]{p.x, p.y, p.z, v.u(), v.v()};
						}
						box.add(new Quad(at, pose.pose().transformDirection(new Vector3f(face.normal())).normalize()));
					}
				});
				share(piece, limb, i, box);
			}
		}
	}

	private static float[] reach(List<Quad> box, int axis) {
		float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
		for (Quad face : box) for (float[] v : face.at) {
			low = Math.min(low, v[axis]);
			high = Math.max(high, v[axis]);
		}
		return new float[]{low, high};
	}

	/** Each face to the side it is on: a box that goes all round the limb has some on each, any other is on one of them. */
	private void share(SuitPiece piece, Limb limb, int index, List<Quad> box) {
		boolean torso = limb == Limb.BODY, head = limb == Limb.HEAD, arm = limb == Limb.RIGHT_ARM || limb == Limb.LEFT_ARM;
		float middle = arm ? limb == Limb.RIGHT_ARM ? -1f : 1f : 0f, halfX = torso || head ? 4.4f : 2.3f, halfZ = head ? 4.5f : torso ? 2.4f : 2.3f;
		float[] x = reach(box, X), y = reach(box, Y), z = reach(box, Z);
		boolean round = x[0] < middle - 0.9f * halfX && x[1] > middle + 0.9f * halfX && z[0] < -0.9f * halfZ && z[1] > 0.9f * halfZ;
		if (!round) {
			Side side = side((x[0] + x[1]) / 2 - middle, torso && piece == SuitPiece.CHEST || head ? (y[0] + y[1]) / 2 - (head ? -4f : 6f) : 0f, (z[0] + z[1]) / 2, halfX, head ? 4.4f : 6.2f, halfZ);
			// The mask goes over the brow all in one piece.
			boolean mask = head && index == 1;
			for (Quad face : box) give(piece, limb, side, face, false, mask);
			return;
		}
		for (Quad face : box) {
			Vector3f n = face.normal;
			Side side = side(n.x, n.y, n.z, 1f, 1f, 1f);
			if (index != 0 && (side == Side.TOP || side == Side.BOTTOM)) { // the rim of a ring: a piece of it goes with each side
				for (Side one : new Side[]{Side.FRONT, Side.BACK, Side.RIGHT, Side.LEFT}) give(piece, limb, one, wedge(face, one, middle, halfX - THICK), false, false);
			} else if (head && side == Side.FRONT) { // the brow goes with the mask, what is around the face with the cheeks
				Quad left = clip(face, X, 3.5f, -1f), rest = clip(face, X, 3.5f, 1f), right = rest == null ? null : clip(rest, X, -3.5f, 1f);
				give(piece, limb, Side.LEFT, left, true, false);
				give(piece, limb, Side.RIGHT, right, true, false);
				give(piece, limb, Side.FRONT, rest == null ? null : clip(rest, X, -3.5f, -1f), true, false);
			} else {
				give(piece, limb, side, face, index == 0, false);
			}
		}
	}

	private static Side side(float x, float y, float z, float halfX, float halfY, float halfZ) {
		x /= halfX;
		y /= halfY;
		z /= halfZ;
		if (Math.abs(y) > Math.abs(x) && Math.abs(y) > Math.abs(z)) return y < 0 ? Side.TOP : Side.BOTTOM;
		return Math.abs(z) >= Math.abs(x) ? z < 0 ? Side.FRONT : Side.BACK : x < 0 ? Side.RIGHT : Side.LEFT;
	}

	/** To the plates of that side, cut where they are. @param shell the plate itself, not something on it @param whole not to be cut */
	private void give(SuitPiece piece, Limb limb, Side side, Quad face, boolean shell, boolean whole) {
		if (face == null) return;
		for (Plate plate : CaseRig.plates()) {
			if (plate.piece != piece || plate.limb != limb || plate.side != side) continue;
			Quad cut = whole ? plate.region[1] < -100f ? face : null : within(face, plate.region);
			if (cut == null) continue;
			faces.get(plate).add(cut);
			float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
			for (float[] v : cut.at) {
				low = Math.min(low, v[V]);
				high = Math.max(high, v[V]);
			}
			if (high <= PALMS + 1e-4f || low < EYES_TO && high > EYES_FROM && whole) glows.get(plate).add(cut);
			if (shell) back(cut, backs.get(plate));
		}
	}

	/** Its other side, which is that of the case, and its edges. */
	private static void back(Quad face, List<Quad> out) {
		Vector3f n = face.normal;
		int n0 = face.at.length;
		float[][] inner = new float[n0][];
		float[] y = reach(List.of(face), Math.abs(n.y) > 0.5f ? Z : Y);
		for (int i = 0; i < n0; i++) {
			float[] v = face.at[i];
			float across = Math.abs(n.x) > 0.5f ? v[Z] : v[X], along = (Math.abs(n.y) > 0.5f ? v[Z] : v[Y]) - y[0];
			inner[i] = new float[]{v[X] - n.x * THICK, v[Y] - n.y * THICK, v[Z] - n.z * THICK, (across / SCALE + 8f) / 16f, (2.5f + Math.min(7.4f, along / SCALE)) / 16f};
		}
		out.add(new Quad(inner, n.negate(new Vector3f())));
		for (int i = 0; i < n0; i++) {
			float[] a = face.at[i], b = face.at[(i + 1) % n0], c = inner[(i + 1) % n0], d = inner[i];
			Vector3f way = new Vector3f(b[X] - a[X], b[Y] - a[Y], b[Z] - a[Z]);
			if (way.length() < 0.05f) continue;
			out.add(new Quad(new float[][]{{a[X], a[Y], a[Z], 0.05f, 0.7f}, {b[X], b[Y], b[Z], 0.4f, 0.7f}, {c[X], c[Y], c[Z], 0.4f, 0.73f}, {d[X], d[Y], d[Z], 0.05f, 0.73f}}, way.cross(n).normalize()));
		}
	}

	// ------------------------------------------------------------------------------------------------ the case

	/** The boxes of its item, whose units become pixels: standing on the chest, its handle up. */
	private void suitcase(JsonObject model) {
		for (JsonElement element : model.getAsJsonArray("elements")) {
			JsonObject box = element.getAsJsonObject(), sides = box.getAsJsonObject("faces");
			float[] a = vec(box.getAsJsonArray("from")), b = vec(box.getAsJsonArray("to"));
			float x0 = (a[0] - 8f) * SCALE, x1 = (b[0] - 8f) * SCALE, y0 = (7f - b[1]) * SCALE, y1 = (7f - a[1]) * SCALE, z0 = (8f - b[2]) * SCALE, z1 = (8f - a[2]) * SCALE;
			for (Side side : Side.values()) {
				// The item stands the other way up, and looks behind it.
				String name = new String[]{"south", "north", "west", "east", "up", "down"}[side.ordinal()];
				if (!sides.has(name)) continue;
				float[] uv = vec(sides.getAsJsonObject(name).getAsJsonArray("uv"));
				shell(face(side, x0, y0, z0, x1, y1, z1, uv), y1 < -CaseRig.TALL + 0.01f);
			}
		}
		// Red plates around a light, in the dark: what one sees of the armour in there.
		shell(face(Side.BACK, -CaseRig.WIDE + 0.2f, -CaseRig.TALL + 0.2f, -0.8f, CaseRig.WIDE - 0.2f, CaseRig.TALL - 0.2f, -0.8f, new float[]{8f, 10f, 16f, 16f}), false);
	}

	private static float[] vec(JsonArray json) {
		float[] v = new float[json.size()];
		for (int i = 0; i < v.length; i++) v[i] = json.get(i).getAsFloat();
		return v;
	}

	private static Quad face(Side side, float x0, float y0, float z0, float x1, float y1, float z1, float[] uv) {
		float u0 = uv[0] / 16f, v0 = uv[1] / 16f, u1 = uv[2] / 16f, v1 = uv[3] / 16f;
		float[][] at = switch (side) {
			case FRONT, BACK -> {
				float z = side == Side.FRONT ? z0 : z1;
				yield new float[][]{{x0, y0, z, u0, v0}, {x1, y0, z, u1, v0}, {x1, y1, z, u1, v1}, {x0, y1, z, u0, v1}};
			}
			case RIGHT, LEFT -> {
				float x = side == Side.RIGHT ? x0 : x1;
				yield new float[][]{{x, y0, z0, u0, v0}, {x, y0, z1, u1, v0}, {x, y1, z1, u1, v1}, {x, y1, z0, u0, v1}};
			}
			case TOP, BOTTOM -> {
				float y = side == Side.TOP ? y0 : y1;
				yield new float[][]{{x0, y, z0, u0, v0}, {x1, y, z0, u1, v0}, {x1, y, z1, u1, v1}, {x0, y, z1, u0, v1}};
			}
		};
		return new Quad(at, new Vector3f(side.x, side.y, side.z));
	}

	/** What sticks out of the front, of the back or of a side goes with it, whichever way it looks. */
	private void shell(Quad face, boolean handle) {
		for (Plate plate : CaseRig.plates()) {
			if (plate.piece != null) continue;
			boolean its = plate.side == Side.TOP && plate.region[4] < 0f;
			if (handle || its) {
				if (handle && its) faces.get(plate).add(face);
				continue;
			}
			boolean flat = face.normal.y != 0f, wall = plate.side == Side.TOP || plate.side == Side.BOTTOM;
			float[] y = reach(List.of(face), Y);
			boolean rim = flat && Math.abs(y[0]) < CaseRig.TALL - 0.05f;
			Quad part = face;
			if (rim) { // of the seam and of the lock
				if (wall) continue;
				if (plate.side == Side.LEFT || plate.side == Side.RIGHT) part = clip(clip(clip(face, Z, -CaseRig.DEEP, -1f), Z, CaseRig.DEEP, 1f), v -> plate.side.x * v[X] - CaseRig.WIDE);
			} else if (flat ? !wall || plate.side.y != face.normal.y : wall || !faces(plate.side, face)) {
				continue;
			}
			if (part != null && (plate.side == Side.LEFT || plate.side == Side.RIGHT)) part = clip(part, X, 0f, plate.side == Side.LEFT ? -1f : 1f);
			Quad cut = part == null ? null : within(part, plate.region);
			if (cut != null) faces.get(plate).add(cut);
		}
	}

	private static boolean faces(Side side, Quad face) {
		// The flanks of what sticks out in front, or behind, go with it.
		float[] x = reach(List.of(face), X);
		if (face.normal.x != 0f && Math.abs(x[0]) < CaseRig.WIDE - 0.05f) return side == Side.FRONT || side == Side.BACK;
		return side.x == face.normal.x && side.z == face.normal.z;
	}

	// ------------------------------------------------------------------------------------------------ cutting

	private static Quad within(Quad face, float[] region) {
		Quad left = face;
		for (int axis = X; axis <= Z && left != null; axis++) {
			// Flat along that way: on one side of the cut, not on both.
			left = clip(left, axis, region[axis], -1f);
			if (left != null) left = clip(left, axis, region[axis + 3], 1f);
		}
		return left;
	}

	/** What there is of it on that side, outside of the limb. */
	private static Quad wedge(Quad face, Side side, float middle, float half) {
		Quad left = clip(face, v -> side.x * (v[X] - middle) + side.z * v[Z] - half);
		for (int way = -1; way <= 1 && left != null; way += 2) {
			int w = way;
			left = clip(left, v -> side.x != 0 ? side.x * (v[X] - middle) - w * v[Z] : side.z * v[Z] - w * (v[X] - middle));
		}
		return left;
	}

	/** What is below that along an axis, or above it if {@code side} is negative; null if nothing is. */
	private static Quad clip(Quad face, int axis, float where, float side) {
		if (face == null) return null;
		float[] reach = reach(List.of(face), axis);
		if (reach[1] - reach[0] < 1e-3f) return side * (where - reach[0]) >= (side > 0f ? 1e-4f : 0f) ? face : null;
		return clip(face, v -> side * (where - v[axis]));
	}

	private interface Within {
		float at(float[] v);
	}

	private static Quad clip(Quad face, Within within) {
		List<float[]> kept = new ArrayList<>();
		for (int i = 0; i < face.at.length; i++) {
			float[] a = face.at[i], b = face.at[(i + 1) % face.at.length];
			float da = within.at(a), db = within.at(b);
			if (da >= 0f) kept.add(a);
			if (da >= 0f == db >= 0f || Math.abs(da - db) < 1e-6f) continue;
			float[] between = new float[5];
			for (int k = 0; k < 5; k++) between[k] = a[k] + (b[k] - a[k]) * da / (da - db);
			kept.add(between);
		}
		if (kept.size() < 3 || area(kept) < 1e-3f) return null;
		return new Quad(kept.toArray(float[][]::new), face.normal);
	}

	private static float area(List<float[]> at) {
		Vector3f all = new Vector3f(), a = new Vector3f(at.getFirst());
		for (int i = 1; i + 1 < at.size(); i++) all.add(new Vector3f(at.get(i)).sub(a).cross(new Vector3f(at.get(i + 1)).sub(a)));
		return all.length() / 2f;
	}
}
