package com.mcumod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelPart.Cube;
import net.minecraft.client.model.geom.ModelPart.Polygon;
import net.minecraft.client.model.geom.ModelPart.Vertex;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Cuts the model of a closed suit along its hinges for {@link OpenSuitModel}. The very faces it has are shared out, or cut in two with the
 * pixels they had: shut, there is no telling it from the model it comes from. In pixels, y down, the front towards -z.
 */
final class SuitCut {

	/** Where the gauntlets begin, below the shoulder, and the boots, below the hip. */
	private static final float WRIST = SuitModelLoader.WRIST, KNEE = 6.5f;
	/** What sticks out of a cut by less than that goes with the rest. */
	private static final float SLIVER = 0.9f;
	/** Behind the mask: how much of the shell goes with it. */
	private static final float MASK = 1f;
	/** What the visor turns around, and the nape: that is cut there too. */
	static final float EARS = -4.2f, CROWN = -8.4f, NAPE = 1.1f;
	/** The hinge of a front that lifts from the brow, just under the dome; and what stays around the face then: the cheeks, from there out, and the chin, from there down. */
	static final float BROW = -8.3f, BROW_FRONT = -4.6f;
	private static final float CHEEKS = 3.5f, CHIN = -0.9f;

	/** Where the front of the torso is cut, and its hinges are; the same for the arms, and the legs, which are cut through the middle. */
	private record Size(float chest, float hinge, float arm, float leg) {
	}

	/** Of the suits that are not the Hulkbuster. */
	static final float CHEST = -1.25f, HINGE = 4.4f;
	private static final Size PLAIN = new Size(CHEST, HINGE, 3.4f, 2.4f), WIDE = new Size(-3f, 7f, 8f, 4f);

	/** A box, or what is left of it, in the limb it belongs to. @param index of the box there */
	private record Piece(int index, PartPose at, List<Polygon> faces) {

		/** Along x, y or z. */
		private float[] reach(int axis) {
			float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
			for (Polygon face : faces) for (Vertex v : face.vertices()) {
				float p = in(at, v).get(axis);
				low = Math.min(low, p);
				high = Math.max(high, p);
			}
			return new float[]{low, high};
		}

		/** What is below that and what is above, one of them null if it is not worth cutting. */
		private Piece[] halves(int axis, float where) {
			float[] reach = reach(axis);
			if (where - reach[0] < SLIVER || reach[1] - where < SLIVER) return (reach[0] + reach[1]) / 2 < where ? new Piece[]{this, null} : new Piece[]{null, this};
			return cut(axis, where);
		}

		private Piece[] cut(int axis, float where) {
			List<Polygon> below = new ArrayList<>(), above = new ArrayList<>();
			for (Polygon face : faces) {
				clip(face, axis, where, 1f, below);
				clip(face, axis, where, -1f, above);
			}
			return new Piece[]{new Piece(index, at, below), new Piece(index, at, above)};
		}

		private void clip(Polygon face, int axis, float where, float side, List<Polygon> out) {
			List<Vertex> kept = new ArrayList<>();
			Vertex[] all = face.vertices();
			for (int i = 0; i < all.length; i++) {
				Vertex a = all[i], b = all[(i + 1) % all.length];
				float da = side * (where - in(at, a).get(axis)), db = side * (where - in(at, b).get(axis));
				if (da >= 0f) kept.add(a);
				if (da >= 0f == db >= 0f || Math.abs(da - db) < 1e-5f) continue;
				float t = da / (da - db);
				kept.add(new Vertex(a.x() + t * (b.x() - a.x()), a.y() + t * (b.y() - a.y()), a.z() + t * (b.z() - a.z()), a.u() + t * (b.u() - a.u()), a.v() + t * (b.v() - a.v())));
			}
			// Four corners each, as the game draws them.
			for (int i = 1; i + 1 < kept.size(); i += 2) {
				out.add(new Polygon(new Vertex[]{kept.get(0), kept.get(i), kept.get(i + 1), kept.get(Math.min(i + 2, kept.size() - 1))}, face.normal()));
			}
		}
	}

	private static Vector3f in(PartPose at, Vertex v) {
		return new Vector3f(v.x() * at.xScale(), v.y() * at.yScale(), v.z() * at.zScale()).rotate(new Quaternionf().rotationZYX(at.zRot(), at.yRot(), at.xRot())).add(at.x(), at.y(), at.z());
	}

	/** What hangs from one hinge, or from none. */
	private static final class Group {
		private final String name;
		private final PartPose hinge;
		/** Each under the name its box has in the closed model. */
		private final Map<Integer, Piece> pieces = new LinkedHashMap<>();

		private Group(String name, float x, float y, float z) {
			this.name = name;
			hinge = PartPose.offset(x, y, z);
		}

		private void add(Piece piece) {
			if (piece == null || piece.faces.isEmpty()) return;
			pieces.computeIfAbsent(piece.index, i -> new Piece(i, piece.at, new ArrayList<>())).faces.addAll(piece.faces);
		}

		private ModelPart made() {
			Map<String, ModelPart> parts = new LinkedHashMap<>();
			for (Piece piece : pieces.values()) {
				PartPose at = piece.at;
				List<Cube> cubes = new ArrayList<>();
				for (int i = 0; i < piece.faces.size(); i += 6) cubes.add(cube(piece.faces.subList(i, Math.min(i + 6, piece.faces.size()))));
				ModelPart part = new ModelPart(cubes, Map.of());
				part.setInitialPose(new PartPose(at.x() - hinge.x(), at.y() - hinge.y(), at.z() - hinge.z(), at.xRot(), at.yRot(), at.zRot(), at.xScale(), at.yScale(), at.zScale()));
				part.resetPose();
				parts.put("box" + piece.index, part);
			}
			return part(parts, hinge);
		}
	}

	private static Map<String, ModelPart> made(Group... groups) {
		Map<String, ModelPart> all = new LinkedHashMap<>();
		for (Group group : groups) all.put(group.name, group.made());
		return all;
	}

	/** Draws the faces it was given. Sodium draws the others from the size they were made with, whatever their faces have become. */
	private static final class Cut extends Cube {

		private Cut(Set<Direction> faces) {
			super(0, 0, 0f, 0f, 0f, 1f, 1f, 1f, 0f, 0f, 0f, false, 64f, 64f, faces);
		}

		@Override
		public void compile(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int colour) {
			Vector3f normal = new Vector3f(), at = new Vector3f();
			for (Polygon face : polygons) {
				pose.transformNormal(face.normal(), normal);
				for (Vertex v : face.vertices()) {
					pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), at);
					out.addVertex(at.x, at.y, at.z, colour, v.u(), v.v(), overlay, light, normal.x, normal.y, normal.z);
				}
			}
		}
	}

	/** One with these faces, up to six of them. */
	private static Cube cube(List<Polygon> faces) {
		Set<Direction> as = EnumSet.noneOf(Direction.class);
		for (int i = 0; i < faces.size(); i++) as.add(Direction.values()[i]);
		Cube cube = new Cut(as);
		for (int i = 0; i < faces.size(); i++) cube.polygons[i] = faces.get(i);
		return cube;
	}

	private static ModelPart part(Map<String, ModelPart> children, PartPose at) {
		ModelPart part = new ModelPart(List.of(), children);
		part.setInitialPose(at);
		part.resetPose();
		return part;
	}

	private SuitCut() {
	}

	/** What is inside, cut the same way. That of the Hulkbuster is far from its shells: only its back has any. */
	static ModelPart lining(ModelPart closed, boolean wide) {
		return lining(closed, wide, false);
	}

	/** @param brow see {@link #open(ModelPart, boolean, boolean, boolean)} */
	static ModelPart lining(ModelPart closed, boolean wide, boolean brow) {
		ModelPart lining = open(closed, false, wide, brow);
		if (brow) lining.getChild("head").getChild(OpenSuitModel.VISOR).visible = false; // bare iron on both sides, and no lamps
		if (wide) for (String limb : new String[]{"right_arm", "left_arm", "right_leg", "left_leg"}) for (String half : new String[]{OpenSuitModel.UPPER, OpenSuitModel.LOWER}) {
			for (String shell : new String[]{OpenSuitModel.FRONT, OpenSuitModel.BACK}) lining.getChild(limb).getChild(half).getChild(shell).visible = false;
		}
		return lining;
	}

	/** @param closed the model of one slot */
	static ModelPart open(ModelPart closed, boolean boots, boolean wide) {
		return open(closed, boots, wide, false);
	}

	/** @param brow the front of its helmet is one plate of iron on a hinge at the brow; the others have a mask that comes out of its frame and goes over it */
	static ModelPart open(ModelPart closed, boolean boots, boolean wide, boolean brow) {
		Size size = wide ? WIDE : PLAIN;
		Map<String, ModelPart> limbs = new HashMap<>();
		limbs.put("head", limb(closed.getChild("head"), head(boxes(closed.getChild("head")), brow)));
		limbs.put("body", limb(closed.getChild("body"), body(boxes(closed.getChild("body")), size)));
		for (int side = -1; side <= 1; side += 2) {
			String name = side < 0 ? "right_" : "left_";
			ModelPart arm = closed.getChild(name + "arm"), leg = closed.getChild(name + "leg");
			limbs.put(name + "arm", limb(arm, shells(boxes(arm), wide ? Float.MAX_VALUE : WRIST, side * size.arm)));
			// A boot is one shell, whatever its height; a leg has its shins apart, for there is a boot around them.
			limbs.put(name + "leg", limb(leg, shells(boxes(leg), boots ? -Float.MAX_VALUE : KNEE, side * size.leg)));
		}
		return part(limbs, PartPose.ZERO);
	}

	private static ModelPart limb(ModelPart closed, Map<String, ModelPart> groups) {
		return part(groups, closed.getInitialPose());
	}

	/** In the order they are drawn in, which decides between two that touch: cut or not, the same one is seen. */
	private static List<Piece> boxes(ModelPart limb) {
		Map<String, List<Polygon>> faces = new LinkedHashMap<>();
		limb.visit(new PoseStack(), (pose, path, index, cube) -> faces.computeIfAbsent(path, p -> new ArrayList<>()).addAll(List.of(cube.polygons)));
		List<Piece> all = new ArrayList<>();
		faces.forEach((path, some) -> {
			if (path.startsWith("/box")) all.add(new Piece(Integer.parseInt(path.substring(4)), limb.getChild(path.substring(1)).getInitialPose(), some));
		});
		return all;
	}

	/** The mask goes up, with what the shell has just behind it: the cheeks and the chin stay around the face. The nape swings back. */
	private static Map<String, ModelPart> head(List<Piece> boxes, boolean brow) {
		Group shell = new Group(OpenSuitModel.SHELL, 0f, 0f, 0f), visor = brow ? new Group(OpenSuitModel.VISOR, 0f, BROW, BROW_FRONT) : new Group(OpenSuitModel.VISOR, 0f, EARS, 0f), nape = new Group(OpenSuitModel.NAPE, 0f, CROWN, NAPE);
		Piece mask = boxes.stream().filter(SuitCut::isMask).findFirst().orElse(null);
		for (Piece box : boxes) {
			if (box == mask) {
				visor.add(box);
				continue;
			}
			Piece[] back = box.halves(2, NAPE);
			nape.add(back[1]);
			if (back[0] == null) continue;
			float[] z = back[0].reach(2), y = back[0].reach(1);
			if (mask == null || z[0] > -4f || y[1] - y[0] < 7f) { // not the shell
				shell.add(back[0]);
				continue;
			}
			float[] across = brow ? new float[]{-CHEEKS, CHEEKS} : mask.reach(0);
			Piece[] front = back[0].cut(2, z[0] + MASK), right = front[0].cut(0, across[0]), left = right[1].cut(0, across[1]), chin = left[0].cut(1, brow ? CHIN : mask.reach(1)[1]);
			for (Piece stays : new Piece[]{front[1], right[0], left[1], chin[1]}) shell.add(stays);
			visor.add(chin[0]);
		}
		return made(shell, visor, nape);
	}

	/** Flat, in front of the shell, and as wide as a face. */
	private static boolean isMask(Piece box) {
		float[] x = box.reach(0), y = box.reach(1), z = box.reach(2);
		return z[0] < -3.5f && z[1] - z[0] <= 1.1f && x[1] - x[0] > 5f && y[1] - y[0] > 5f;
	}

	/** Two doors in front; the back stays, and what lies on the shoulders. */
	private static Map<String, ModelPart> body(List<Piece> boxes, Size size) {
		Group shell = new Group(OpenSuitModel.SHELL, 0f, 0f, 0f), right = new Group(OpenSuitModel.RIGHT, -size.hinge, 0f, size.chest), left = new Group(OpenSuitModel.LEFT, size.hinge, 0f, size.chest);
		for (Piece box : boxes) {
			float[] y = box.reach(1);
			if (y[0] + y[1] < 0f) {
				shell.add(box);
				continue;
			}
			Piece[] deep = box.halves(2, size.chest);
			shell.add(deep[1]);
			if (deep[0] == null) continue;
			Piece[] doors = deep[0].halves(0, 0f);
			right.add(doors[0]);
			left.add(doors[1]);
		}
		return made(shell, right, left);
	}

	/** Two shells that hang from the outer edge, above that height and below it: an arm and its glove. */
	private static Map<String, ModelPart> shells(List<Piece> boxes, float split, float hinge) {
		Map<String, ModelPart> both = new HashMap<>();
		Group[] fronts = new Group[2], backs = new Group[2];
		for (int i = 0; i < 2; i++) {
			fronts[i] = new Group(OpenSuitModel.FRONT, hinge, 0f, 0f);
			backs[i] = new Group(OpenSuitModel.BACK, hinge, 0f, 0f);
		}
		for (Piece box : boxes) {
			float[] y = box.reach(1);
			Piece[] parts = y[0] < split - 0.5f && y[1] > split + 2f ? box.cut(1, split) : y[0] >= split - 0.6f ? new Piece[]{null, box} : new Piece[]{box, null};
			for (int i = 0; i < 2; i++) {
				if (parts[i] == null) continue;
				Piece[] deep = parts[i].halves(2, 0f);
				fronts[i].add(deep[0]);
				backs[i].add(deep[1]);
			}
		}
		for (int i = 0; i < 2; i++) both.put(i == 0 ? OpenSuitModel.UPPER : OpenSuitModel.LOWER, part(made(fronts[i], backs[i]), PartPose.ZERO));
		return both;
	}
}
