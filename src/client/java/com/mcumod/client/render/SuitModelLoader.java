package com.mcumod.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.story.entity.Trooper;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.client.model.geom.ModelPart;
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
	static final float WRIST = 4f;

	/** A suit with holes in it: what covers the limbs, or what is seen under it. */
	enum Depth {
		/** Its pictures come twice, one below the other: the left limbs have holes of their own. */
		OVER,
		/** The limbs alone, close to the body, with the same pictures. */
		UNDER
	}

	/** How far from the body it is: closer than the thinnest of what covers it, and that of the legs under that of the boots and the chest. */
	private static final float LEGS_UNDER = 0.12f, OTHERS_UNDER = 0.16f;

	private SuitModelLoader() {
	}

	static LayerDefinition load(String suitId, String slot, Depth depth) {
		return slot(at(suitId, depth), slot);
	}

	static LayerDefinition loadPart(String suitId, SuitPart which, Depth depth) {
		return part(at(suitId, depth), which);
	}

	/** The same file, as if the suit had been drawn that way. */
	private static JsonObject at(String suitId, Depth depth) {
		JsonObject json = read("/assets/mcu/suit_models/" + suitId + ".json");
		JsonArray size = json.getAsJsonArray("texture_size");
		int height = size.get(1).getAsInt();
		size.set(1, new JsonPrimitive(height * 2));
		JsonObject slots = json.getAsJsonObject("slots");
		for (String slot : slots.keySet()) {
			JsonObject parts = slots.getAsJsonObject(slot);
			if (depth == Depth.UNDER) {
				float[] grow = new float[3];
				java.util.Arrays.fill(grow, slot.equals("legs") ? LEGS_UNDER : OTHERS_UNDER);
				for (String part : parts.keySet()) { // the limb itself comes before the plates over it
					JsonObject limb = parts.getAsJsonArray(part).get(0).getAsJsonObject();
					limb.add("grow", new com.google.gson.Gson().toJsonTree(grow));
					JsonArray alone = new JsonArray();
					alone.add(limb);
					parts.add(part, alone);
				}
			}
			for (String limb : new String[]{"arm", "leg"}) {
				if (!parts.has(limb)) continue;
				JsonArray left = parts.getAsJsonArray(limb).deepCopy();
				for (JsonElement box : left) {
					JsonArray uv = box.getAsJsonObject().getAsJsonArray("uv");
					uv.set(1, new JsonPrimitive(uv.get(1).getAsInt() + height));
				}
				parts.add(LEFT + limb, left);
			}
		}
		return json;
	}

	/** Boxes of a left limb that are not those of the right one mirrored; still given as if they were. */
	private static final String LEFT = "left_";

	private static String left(JsonObject parts, String limb) {
		return parts.has(LEFT + limb) ? LEFT + limb : limb;
	}

	/** Model of one part of a chestplate that comes apart. */
	static LayerDefinition loadPart(String suitId, SuitPart which) {
		return part(read("/assets/mcu/suit_models/" + suitId + ".json"), which);
	}

	private static LayerDefinition part(JsonObject json, SuitPart which) {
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
			for (JsonElement element : parts.getAsJsonArray(left ? left(parts, "arm") : "arm")) {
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
		// Not PartPose.scaled(), which moves the middle of the box as well.
		arm.addOrReplaceChild(name, cubes, new PartPose((mirror ? -1f : 1f) * (from[0] + size[0] / 2f), from[1] + size[1] / 2f, from[2] + size[2] / 2f,
				0f, 0f, 0f, 1f + 2f * grow[0] / size[0], 1f + 2f * grow[1] / size[1], 1f + 2f * grow[2] / size[2]));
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
	public static LayerDefinition loadLimb(String id, String limb, boolean mirror) {
		JsonObject json = read("/assets/mcu/suit_models/" + id + ".json");
		MeshDefinition mesh = new MeshDefinition();
		int index = 0;
		for (JsonElement element : json.getAsJsonObject("slots").getAsJsonObject("chest").getAsJsonArray(limb)) addBox(mesh.getRoot(), "box" + index++, element.getAsJsonObject(), mirror);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Model of one armour slot ("head", "chest", "legs", "feet"); parts without boxes stay empty. */
	public static LayerDefinition load(String suitId, String slot) {
		return slot(read("/assets/mcu/suit_models/" + suitId + ".json"), slot);
	}

	/** The body of an agent of S.H.I.E.L.D., and in its head the parts "face_0", "face_1"...: one is to be shown, whoever they are. */
	public static LayerDefinition loadFaces(String id) {
		JsonObject json = read("/assets/mcu/suit_models/" + id + ".json"), slots = json.getAsJsonObject("slots");
		MeshDefinition mesh = mesh(slots.getAsJsonObject("all"));
		for (int i = 0; i < Trooper.FACES; i++) part(mesh.getRoot().getChild("head"), slots.getAsJsonObject("face_" + i), "head", "face_" + i, PartPose.ZERO, false);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Those parts, or none for a body with a head of its own. */
	public static ModelPart[] faces(ModelPart head) {
		ModelPart[] faces = new ModelPart[head.hasChild("face_0") ? Trooper.FACES : 0];
		for (int i = 0; i < faces.length; i++) faces[i] = head.getChild("face_" + i);
		return faces;
	}

	/** A body with a cape that moves by itself: the part "cape" of its back, hung there. */
	static LayerDefinition loadCaped(String id, PartPose at) {
		JsonObject json = read("/assets/mcu/suit_models/" + id + ".json"), slots = json.getAsJsonObject("slots");
		MeshDefinition mesh = mesh(slots.getAsJsonObject("all"));
		part(mesh.getRoot().getChild("body"), slots.getAsJsonObject("cape"), "cape", "cape", at, false);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** A body, and what its file lists as "moving": parts with a name of their own under a limb, the "root" or another of them, to be turned or hidden (tools/moving_bodies.py). */
	public static LayerDefinition loadMoving(String id) {
		JsonObject json = read("/assets/mcu/suit_models/" + id + ".json");
		MeshDefinition mesh = mesh(json.getAsJsonObject("slots").getAsJsonObject("all"));
		Map<String, PartDefinition> parts = new HashMap<>();
		parts.put("root", mesh.getRoot());
		for (String limb : new String[]{"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) parts.put(limb, mesh.getRoot().getChild(limb));
		for (JsonElement element : json.getAsJsonArray("moving")) {
			JsonObject one = element.getAsJsonObject();
			float[] at = vec(one, "at");
			String name = one.get("name").getAsString();
			parts.put(name, part(parts.get(one.get("on").getAsString()), one, "boxes", name, PartPose.offset(at[0], at[1], at[2]), one.has("mirror")));
		}
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	private static LayerDefinition slot(JsonObject json, String slot) {
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh(json.getAsJsonObject("slots").getAsJsonObject(slot)), size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	static MeshDefinition mesh(JsonObject parts) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		// Part names and pivots must match the vanilla humanoid: poses are copied by name from the wearer's model.
		PartDefinition head = part(root, parts, "head", "head", PartPose.ZERO, false);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		part(root, parts, "body", "body", PartPose.ZERO, false);
		part(root, parts, "arm", "right_arm", PartPose.offset(-5f, 2f, 0f), false);
		part(root, parts, left(parts, "arm"), "left_arm", PartPose.offset(5f, 2f, 0f), true);
		part(root, parts, "leg", "right_leg", PartPose.offset(-1.9f, 12f, 0f), false);
		part(root, parts, left(parts, "leg"), "left_leg", PartPose.offset(1.9f, 12f, 0f), true);
		return mesh;
	}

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
		part(root, parts, "leg", "right_leg", PartPose.offset(-1.9f, 12f, 0f), false);
		part(root, parts, "leg", "left_leg", PartPose.offset(1.9f, 12f, 0f), true);
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Dark padding seen inside a suit once it is open. Hidden in the wearer when it is closed. */
	static LayerDefinition loadLining() {
		return LayerDefinition.create(mesh(read("/assets/mcu/suit_models/lining.json").getAsJsonObject("parts")), 64, 64);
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
	static void addBox(PartDefinition parent, String name, JsonObject box, boolean mirror) {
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

	static float[] vec(JsonObject box, String key) {
		float[] out = new float[3];
		if (box.has(key)) {
			JsonArray values = box.getAsJsonArray(key);
			for (int i = 0; i < 3; i++) out[i] = values.get(i).getAsFloat();
		}
		return out;
	}

	public static JsonObject read(String path) {
		try (InputStream in = SuitModelLoader.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("Missing suit model " + path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
