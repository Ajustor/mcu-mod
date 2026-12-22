package com.mcumod.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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
final class SuitModelLoader {

	private SuitModelLoader() {
	}

	/** Model of one armour slot ("head", "chest", "legs", "feet"); parts without boxes stay empty. */
	static LayerDefinition load(String suitId, String slot) {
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
