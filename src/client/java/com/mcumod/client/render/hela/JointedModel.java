package com.mcumod.client.render.hela;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcumod.McuMod;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;

/**
 * A body with elbows, knees, a jaw or antlers of its own: {@code assets/mcu/mob_models/<name>.json}, written by tools/hela_bodies.py.
 * Its joints hang from one another in the order of the file; each box turns around its own middle, as on the suits.
 */
public abstract class JointedModel<S extends EntityRenderState> extends EntityModel<S> {

	private record Joint(String name, String parent, JsonObject json) {
	}

	private static final float RAD = Mth.DEG_TO_RAD;
	private final Map<String, ModelPart> joints = new HashMap<>();
	/** From the root down to each. */
	private final Map<String, List<ModelPart>> ways = new HashMap<>();

	protected JointedModel(ModelPart root, String name) {
		super(root);
		for (Joint joint : joints(read(name))) {
			ModelPart part = (joint.parent() == null ? root : joints.get(joint.parent())).getChild(joint.name());
			joints.put(joint.name(), part);
			List<ModelPart> way = new ArrayList<>(joint.parent() == null ? List.of() : ways.get(joint.parent()));
			way.add(part);
			ways.put(joint.name(), way);
		}
	}

	public static ModelLayerLocation location(String name) {
		return new ModelLayerLocation(McuMod.id(name), "joints");
	}

	public static LayerDefinition layer(String name) {
		JsonObject json = read(name);
		MeshDefinition mesh = new MeshDefinition();
		Map<String, PartDefinition> parts = new LinkedHashMap<>();
		for (Joint joint : joints(json)) {
			float[] at = vec(joint.json(), "at"), turn = vec(joint.json(), "turn");
			PartDefinition parent = joint.parent() == null ? mesh.getRoot() : parts.get(joint.parent());
			PartDefinition part = parent.addOrReplaceChild(joint.name(), CubeListBuilder.create(), PartPose.offsetAndRotation(at[0], at[1], at[2], turn[0] * RAD, turn[1] * RAD, turn[2] * RAD));
			boolean mirror = joint.json().has("mirror") && joint.json().get("mirror").getAsBoolean();
			int index = 0;
			for (JsonElement box : joint.json().getAsJsonArray("boxes")) box(part, "box" + index++, box.getAsJsonObject(), mirror);
			parts.put(joint.name(), part);
		}
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	private static List<Joint> joints(JsonObject json) {
		List<Joint> all = new ArrayList<>();
		for (JsonElement element : json.getAsJsonArray("joints")) {
			JsonObject one = element.getAsJsonObject();
			all.add(new Joint(one.get("name").getAsString(), one.has("parent") ? one.get("parent").getAsString() : null, one));
		}
		return all;
	}

	private static void box(PartDefinition parent, String name, JsonObject box, boolean mirror) {
		float[] from = vec(box, "from"), size = vec(box, "size"), grow = vec(box, "grow"), turn = vec(box, "rotation");
		JsonArray uv = box.getAsJsonArray("uv");
		float side = mirror ? -1f : 1f;
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).mirror(mirror)
						.addBox(-size[0] / 2f, -size[1] / 2f, -size[2] / 2f, size[0], size[1], size[2], new CubeDeformation(grow[0], grow[1], grow[2])),
				PartPose.offsetAndRotation(side * (from[0] + size[0] / 2f), from[1] + size[1] / 2f, from[2] + size[2] / 2f, turn[0] * RAD, side * turn[1] * RAD, side * turn[2] * RAD));
	}

	private static float[] vec(JsonObject from, String key) {
		float[] out = new float[3];
		if (from.has(key)) for (int i = 0; i < 3; i++) out[i] = from.getAsJsonArray(key).get(i).getAsFloat();
		return out;
	}

	private static JsonObject read(String name) {
		String path = "/assets/mcu/mob_models/" + name + ".json";
		try (InputStream in = JointedModel.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("Missing model " + path);
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** The boxes of a body that are smaller than that, in cubic pixels: nobody misses them from afar. */
	public List<ModelPart> small(String name, float volume) {
		List<ModelPart> out = new ArrayList<>();
		for (Joint joint : joints(read(name))) {
			int index = 0;
			for (JsonElement box : joint.json().getAsJsonArray("boxes")) {
				float[] size = vec(box.getAsJsonObject(), "size");
				if (size[0] * size[1] * size[2] < volume) out.add(joints.get(joint.name()).getChild("box" + index));
				index++;
			}
		}
		return out;
	}

	public ModelPart joint(String name) {
		return joints.get(name);
	}

	/** Into the frame of that joint, as it was last posed. */
	public void follow(PoseStack pose, String name) {
		ways.get(name).forEach(part -> part.translateAndRotate(pose));
	}

	/** Part of the way towards those angles, in radians. */
	public static void turn(ModelPart part, float in, float x, float y, float z) {
		part.xRot = Mth.lerp(in, part.xRot, x);
		part.yRot = Mth.lerp(in, part.yRot, y);
		part.zRot = Mth.lerp(in, part.zRot, z);
	}

	/** From 0 to 1 between those two times, slowly at both ends. */
	public static float ease(float t, float from, float to) {
		float x = Mth.clamp((t - from) / (to - from), 0f, 1f);
		return x * x * (3 - 2 * x);
	}
}
