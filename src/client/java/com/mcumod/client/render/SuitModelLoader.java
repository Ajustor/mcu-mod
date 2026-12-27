package com.mcumod.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcumod.core.suit.SuitPart;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import net.minecraft.core.Direction;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Turns {@code assets/mcu/suit_models/<suit>.json} (written by tools/gen_suit_models.py) into humanoid model layers.
 * Boxes are described for the right limbs; the left ones are mirrored here.
 */
public final class SuitModelLoader {

	/** Where the gauntlets begin, below the shoulder. */
	private static final float WRIST = 4f;

	private SuitModelLoader() {
	}

	/** Model of one part of a chestplate that comes apart. */
	static LayerDefinition loadPart(String suitId, SuitPart which) {
		JsonObject json = read("/assets/mcu/suit_models/" + suitId + ".json");
		JsonObject parts = json.getAsJsonObject("slots").getAsJsonObject("chest");
		boolean torso = which == SuitPart.TORSO, glove = which == SuitPart.RIGHT_GLOVE || which == SuitPart.LEFT_GLOVE;
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		JsonObject none = new JsonObject();
		part(root, none, "head", "head", PartPose.ZERO, false).addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		part(root, torso ? parts : none, "body", "body", PartPose.ZERO, false);
		for (boolean left : new boolean[]{false, true}) {
			PartDefinition arm = part(root, none, "arm", left ? "left_arm" : "right_arm", PartPose.offset(left ? 5f : -5f, 2f, 0f), false);
			if (torso || left != (which == SuitPart.LEFT_ARM || which == SuitPart.LEFT_GLOVE)) continue;
			int index = 0;
			if (!parts.has("arm")) continue;
			for (JsonElement element : parts.getAsJsonArray("arm")) {
				JsonObject box = element.getAsJsonObject();
				float from = vec(box, "from")[1], to = from + vec(box, "size")[1];
				if (from < WRIST && to > WRIST + 2) addHalf(arm, "box" + index++, box, left, glove);
				else if (from >= WRIST - 0.5f == glove) addBox(arm, "box" + index++, box, left);
			}
		}
		part(root, none, "leg", "right_leg", PartPose.offset(-1.9f, 12f, 0f), false);
		part(root, none, "leg", "left_leg", PartPose.offset(1.9f, 12f, 0f), true);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** The sleeve goes from shoulder to fingers: only its half, with the pixels it has on the whole arm. */
	private static void addHalf(PartDefinition arm, String name, JsonObject box, boolean mirror, boolean lower) {
		float[] from = vec(box, "from"), size = vec(box, "size"), grow = vec(box, "grow");
		JsonArray uv = box.getAsJsonArray("uv");
		int u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt();
		float cut = WRIST - from[1], x = -size[0] / 2f, y = -size[1] / 2f, z = -size[2] / 2f;
		CubeListBuilder cubes = CubeListBuilder.create().mirror(mirror)
				.texOffs(u, v + (lower ? (int) cut : 0)).addBox(x, lower ? y + cut : y, z, size[0], lower ? size[1] - cut : cut, size[2],
						EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST))
				.texOffs(u, v).addBox(x, y, z, size[0], size[1], size[2], EnumSet.of(lower ? Direction.UP : Direction.DOWN));
		arm.addOrReplaceChild(name, cubes, PartPose.offset((mirror ? -1f : 1f) * (from[0] + size[0] / 2f), from[1] + size[1] / 2f, from[2] + size[2] / 2f)
				.withScale(1f).scaled(1f + 2f * grow[0] / size[0], 1f + 2f * grow[1] / size[1], 1f + 2f * grow[2] / size[2]));
	}

	/** One group of boxes of {@code assets/mcu/ship_models/<ship>.json}, around the origin. */
	public static LayerDefinition loadShip(String ship, String group) {
		JsonObject json = read("/assets/mcu/ship_models/" + ship + ".json");
		MeshDefinition mesh = new MeshDefinition();
		int index = 0;
		for (JsonElement element : json.getAsJsonObject("groups").getAsJsonArray(group)) addBox(mesh.getRoot(), "box" + index++, element.getAsJsonObject(), false);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** What a suit has besides a humanoid's limbs: one part of its file, around the origin. */
	static LayerDefinition loadLimb(String id, String limb, boolean mirror) {
		JsonObject json = read("/assets/mcu/suit_models/" + id + ".json");
		MeshDefinition mesh = new MeshDefinition();
		int index = 0;
		for (JsonElement element : json.getAsJsonObject("slots").getAsJsonObject("chest").getAsJsonArray(limb)) addBox(mesh.getRoot(), "box" + index++, element.getAsJsonObject(), mirror);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Model of one armour slot ("head", "chest", "legs", "feet"); parts without boxes stay empty. */
	public static LayerDefinition load(String suitId, String slot) {
		JsonObject json = read("/assets/mcu/suit_models/" + suitId + ".json");
		JsonObject parts = json.getAsJsonObject("slots").getAsJsonObject(slot);

		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// Part names and pivots must match the vanilla humanoid: poses are copied by name from the wearer's model.
		PartDefinition head = part(root, parts, "head", "head", PartPose.ZERO, false);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		part(root, parts, "body", "body", PartPose.ZERO, false);
		part(root, parts, "arm", "right_arm", PartPose.offset(-5f, 2f, 0f), false);
		part(root, parts, "arm", "left_arm", PartPose.offset(5f, 2f, 0f), true);
		part(root, parts, "leg", "right_leg", PartPose.offset(-1.9f, 12f, 0f), false);
		part(root, parts, "leg", "left_leg", PartPose.offset(1.9f, 12f, 0f), true);

		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Where a limb is cut between the fixed back and what opens, and where its hinge is. Right side; the left is mirrored. */
	private record Cut(float z, float hingeX, float hingeY) {
	}

	private static final Cut HEAD = new Cut(-1f, 0f, -8f), BODY = new Cut(0f, -4.5f, 0f), ARM = new Cut(0f, -3.4f, 0f), LEG = new Cut(0f, -2.4f, 0f);
	/** The Hulkbuster is a barrel: its doors hang from the sides of it. */
	private static final Cut WIDE_BODY = new Cut(0f, -6.8f, 0f), WIDE_ARM = new Cut(0f, -8f, 0f), WIDE_LEG = new Cut(0f, -4f, 0f);

	/** What an arm turns into: boxes of the right arm alone. */
	static LayerDefinition loadTool(String id) {
		JsonObject json = read("/assets/mcu/suit_models/" + id + ".json");
		JsonObject parts = json.getAsJsonObject("slots").getAsJsonObject("chest"), none = new JsonObject();
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		part(root, none, "head", "head", PartPose.ZERO, false).addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		part(root, parts, "body", "body", PartPose.ZERO, false);
		part(root, parts, "arm", "right_arm", PartPose.offset(-5f, 2f, 0f), false);
		part(root, none, "arm", "left_arm", PartPose.offset(5f, 2f, 0f), true);
		part(root, none, "leg", "right_leg", PartPose.offset(-1.9f, 12f, 0f), false);
		part(root, none, "leg", "left_leg", PartPose.offset(1.9f, 12f, 0f), true);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Same boxes as {@link #load}, sorted by hinge for {@link OpenSuitModel}. */
	static LayerDefinition loadOpen(String suitId, String slot, boolean wide) {
		JsonObject json = read("/assets/mcu/suit_models/" + suitId + ".json");
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(openMesh(json.getAsJsonObject("slots").getAsJsonObject(slot), wide), size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Dark padding seen inside once it is open. Hidden in the wearer when it is closed. */
	static LayerDefinition loadLining(boolean wide) {
		return LayerDefinition.create(openMesh(read("/assets/mcu/suit_models/lining.json").getAsJsonObject("parts"), wide), 64, 64);
	}

	private static MeshDefinition openMesh(JsonObject parts, boolean wide) {
		Cut torso = wide ? WIDE_BODY : BODY, sleeve = wide ? WIDE_ARM : ARM, trouser = wide ? WIDE_LEG : LEG;
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = openPart(root, parts, "head", "head", PartPose.ZERO, HEAD, false);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		openPart(root, parts, "body", "body", PartPose.ZERO, torso, false);
		openPart(root, parts, "arm", "right_arm", PartPose.offset(-5f, 2f, 0f), sleeve, false);
		openPart(root, parts, "arm", "left_arm", PartPose.offset(5f, 2f, 0f), sleeve, true);
		openPart(root, parts, "leg", "right_leg", PartPose.offset(-1.9f, 12f, 0f), trouser, false);
		openPart(root, parts, "leg", "left_leg", PartPose.offset(1.9f, 12f, 0f), trouser, true);
		return mesh;
	}

	private static PartDefinition openPart(PartDefinition root, JsonObject parts, String source, String name, PartPose pose, Cut cut, boolean mirror) {
		PartDefinition part = root.addOrReplaceChild(name, CubeListBuilder.create(), pose);
		boolean twoDoors = cut == BODY || cut == WIDE_BODY;
		float side = mirror ? -1f : 1f;
		PartPose hinge = PartPose.offset(side * cut.hingeX, cut.hingeY, cut.z);
		PartDefinition right = part.addOrReplaceChild(cut == HEAD ? OpenSuitModel.VISOR : twoDoors ? OpenSuitModel.RIGHT : OpenSuitModel.DOOR, CubeListBuilder.create(), hinge);
		PartDefinition left = twoDoors ? part.addOrReplaceChild(OpenSuitModel.LEFT, CubeListBuilder.create(), PartPose.offset(-cut.hingeX, cut.hingeY, cut.z)) : right;
		if (!parts.has(source)) return part;
		int index = 0;
		for (JsonElement element : parts.getAsJsonArray(source)) {
			JsonObject box = element.getAsJsonObject();
			String id = "box" + index++;
			float[] from = vec(box, "from"), size = vec(box, "size"), rot = vec(box, "rotation");
			float w = size[0], d = size[2];
			boolean straight = rot[0] == 0f && rot[1] == 0f && rot[2] == 0f;
			// Texture offsets are whole numbers: so are the cuts, counted from the back.
			float atZ = cut.z - from[2], cutZ = d - Math.round(d - atZ);
			boolean spansZ = straight && atZ > 0.9f && d - atZ > 0.9f && cutZ > 0f && cutZ < d;
			if (!spansZ && atZ < d / 2f) {
				cube(part, id, box, 0f, w, 0f, d, 0f, 0f, 0f, mirror);
				continue;
			}
			float frontEnd = spansZ ? cutZ : d;
			if (spansZ) cube(part, id, box, 0f, w, cutZ, d, 0f, 0f, 0f, mirror);
			float cutX = Math.round(-from[0]);
			if (twoDoors && straight && cutX > 0f && cutX < w) {
				cube(right, id + "r", box, 0f, cutX, 0f, frontEnd, cut.hingeX, cut.hingeY, cut.z, false);
				cube(left, id + "l", box, cutX, w, 0f, frontEnd, -cut.hingeX, cut.hingeY, cut.z, false);
			} else {
				boolean onLeft = twoDoors && from[0] + w / 2f > 0f;
				cube(onLeft ? left : right, id, box, 0f, w, 0f, frontEnd, onLeft ? -cut.hingeX : cut.hingeX, cut.hingeY, cut.z, mirror);
			}
		}
		return part;
	}

	/** The share of a box between those x and z, counted from its corner, with the pixels it has on the whole box. No face where it was cut. */
	private static void cube(PartDefinition parent, String name, JsonObject box, float x0, float x1, float z0, float z1, float px, float py, float pz, boolean mirror) {
		float[] from = vec(box, "from"), size = vec(box, "size"), grow = vec(box, "grow"), rot = vec(box, "rotation");
		JsonArray uv = box.getAsJsonArray("uv");
		float u = uv.get(0).getAsInt(), v = uv.get(1).getAsInt(), w = size[0], h = size[1], d = size[2], w1 = x1 - x0, d1 = z1 - z0;
		CubeListBuilder cubes = CubeListBuilder.create().mirror(mirror);
		float x = mirror ? w / 2f - x1 : x0 - w / 2f, y = -h / 2f, z = z0 - d / 2f, row = v + d - d1;
		if (z0 == 0f) face(cubes, Direction.NORTH, u + d + x0 - d1, row, x, y, z, w1, h, d1);
		if (z1 == d) face(cubes, Direction.SOUTH, u + 2 * d + w + w - x1 - 2 * d1 - w1, row, x, y, z, w1, h, d1);
		if (x0 == 0f) face(cubes, Direction.WEST, u + d - z1, row, x, y, z, w1, h, d1);
		if (x1 == w) face(cubes, Direction.EAST, u + d + w + z0 - d1 - w1, row, x, y, z, w1, h, d1);
		face(cubes, Direction.DOWN, u + d + x0 - d1, v + d - z1, x, y, z, w1, h, d1);
		face(cubes, Direction.UP, u + d + w + x0 - d1 - w1, v + d - z1, x, y, z, w1, h, d1);
		float side = mirror ? -1f : 1f, rad = (float) (Math.PI / 180.0);
		parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(side * (from[0] + w / 2f - px), from[1] + h / 2f - py, from[2] + d / 2f - pz,
				rot[0] * rad, side * rot[1] * rad, side * rot[2] * rad).scaled(1f + 2f * grow[0] / w, 1f + 2f * grow[1] / h, 1f + 2f * grow[2] / d));
	}

	private static void face(CubeListBuilder cubes, Direction face, float u, float v, float x, float y, float z, float w, float h, float d) {
		cubes.texOffs(Math.round(u), Math.round(v)).addBox(x, y, z, w, h, d, EnumSet.of(face));
	}

	private static PartDefinition part(PartDefinition root, JsonObject parts, String source, String name, PartPose pose,
			boolean mirror) {
		PartDefinition part = root.addOrReplaceChild(name, CubeListBuilder.create(), pose);
		if (!parts.has(source)) return part;
		int index = 0;
		for (JsonElement element : parts.getAsJsonArray(source)) {
			addBox(part, "box" + index++, element.getAsJsonObject(), mirror);
		}
		return part;
	}

	/** Every box is a child part pivoting around its own centre, so that plates can be tilted. */
	private static void addBox(PartDefinition parent, String name, JsonObject box, boolean mirror) {
		float[] from = vec(box, "from");
		float[] size = vec(box, "size");
		float[] grow = vec(box, "grow");
		float[] rot = vec(box, "rotation");
		JsonArray uv = box.getAsJsonArray("uv");
		float side = mirror ? -1f : 1f;

		CubeListBuilder cube = CubeListBuilder.create().texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).mirror(mirror)
				.addBox(-size[0] / 2f, -size[1] / 2f, -size[2] / 2f, size[0], size[1], size[2],
						new CubeDeformation(grow[0], grow[1], grow[2]));
		float toRad = (float) (Math.PI / 180.0);
		parent.addOrReplaceChild(name, cube, PartPose.offsetAndRotation(
				side * (from[0] + size[0] / 2f), from[1] + size[1] / 2f, from[2] + size[2] / 2f,
				rot[0] * toRad, side * rot[1] * toRad, side * rot[2] * toRad));
	}

	private static float[] vec(JsonObject box, String key) {
		float[] out = new float[3];
		if (box.has(key)) {
			JsonArray values = box.getAsJsonArray(key);
			for (int i = 0; i < 3; i++) out[i] = values.get(i).getAsFloat();
		}
		return out;
	}

	private static JsonObject read(String path) {
		try (InputStream in = SuitModelLoader.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("Missing suit model " + path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
