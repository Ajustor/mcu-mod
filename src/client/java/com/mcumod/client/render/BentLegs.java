package com.mcumod.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;

/**
 * Legs with a knee, for a sculpted body that sits: the boxes of its own legs, cut in two, with the pixels they have on the whole ones. They replace them for as
 * long as he sits.
 */
final class BentLegs {

	/** Below the hip. The thigh goes past it, so that the knee has no hole. */
	private static final float KNEE = 6, THIGH = 8;
	/** What hangs behind the leg is sat on. */
	private static final float SAT_ON = 5;

	private final ModelPart[] whole, thighs, shins;

	BentLegs(ModelPart root) {
		whole = new ModelPart[]{root.getChild("right_leg"), root.getChild("left_leg")};
		thighs = new ModelPart[]{root.getChild("right_thigh"), root.getChild("left_thigh")};
		shins = new ModelPart[]{thighs[0].getChild("shin"), thighs[1].getChild("shin")};
	}

	/** The whole body of that file, and these legs besides. */
	static LayerDefinition layer(String id) {
		JsonObject json = SuitModelLoader.read("/assets/mcu/suit_models/" + id + ".json"), parts = json.getAsJsonObject("slots").getAsJsonObject("all");
		MeshDefinition mesh = SuitModelLoader.mesh(parts);
		for (boolean left : new boolean[]{false, true}) {
			PartDefinition thigh = mesh.getRoot().addOrReplaceChild(left ? "left_thigh" : "right_thigh", CubeListBuilder.create(), PartPose.offset(left ? 1.9f : -1.9f, 12, 0));
			PartDefinition shin = thigh.addOrReplaceChild("shin", CubeListBuilder.create(), PartPose.offset(0, KNEE, 0));
			int index = 0;
			for (JsonElement element : parts.getAsJsonArray("leg")) {
				JsonObject box = element.getAsJsonObject();
				float[] from = SuitModelLoader.vec(box, "from"), size = SuitModelLoader.vec(box, "size");
				String name = "box" + index++;
				if (from[1] >= KNEE - 1) {
					SuitModelLoader.addBox(shin, name, lowered(box, from), left);
					continue;
				}
				upper(thigh, name, box, from, size, (from[2] > 0 ? SAT_ON : THIGH) - from[1], left);
				if (size[0] >= 4 && size[2] >= 4) lower(shin, name, box, from, size, left);
			}
		}
		JsonArray size = json.getAsJsonArray("texture_size");
		return LayerDefinition.create(mesh, size.get(0).getAsInt(), size.get(1).getAsInt());
	}

	/** Counted from the knee. */
	private static JsonObject lowered(JsonObject box, float[] from) {
		JsonObject copy = box.deepCopy();
		from[1] -= KNEE;
		copy.add("from", new com.google.gson.Gson().toJsonTree(from));
		return copy;
	}

	/** The top of a box, tilted around the middle the whole of it has. */
	private static void upper(PartDefinition thigh, String name, JsonObject box, float[] from, float[] size, float height, boolean mirror) {
		float[] grow = SuitModelLoader.vec(box, "grow"), rot = SuitModelLoader.vec(box, "rotation");
		float x = (float) Math.toRadians(rot[0]), z = (float) Math.toRadians(rot[2]), up = (size[1] - height) / 2, side = mirror ? -1 : 1;
		float right = (float) (Math.sin(z) * Math.cos(x)) * up, rise = (float) (Math.cos(z) * Math.cos(x)) * up, back = (float) -Math.sin(x) * up;
		JsonArray uv = box.getAsJsonArray("uv");
		thigh.addOrReplaceChild(name, CubeListBuilder.create().texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).mirror(mirror)
						.addBox(-size[0] / 2, -height / 2, -size[2] / 2, size[0], height, size[2], new CubeDeformation(grow[0], grow[1], grow[2])),
				PartPose.offsetAndRotation(side * (from[0] + size[0] / 2 + right), from[1] + size[1] / 2 - rise, from[2] + size[2] / 2 + back, x, 0, side * z));
	}

	/** The bottom of the limb itself. */
	private static void lower(PartDefinition shin, String name, JsonObject box, float[] from, float[] size, boolean mirror) {
		float[] grow = SuitModelLoader.vec(box, "grow");
		JsonArray uv = box.getAsJsonArray("uv");
		int cut = (int) (KNEE - from[1]);
		shin.addOrReplaceChild(name, CubeListBuilder.create().mirror(mirror).texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt() + cut)
				.addBox(-size[0] / 2, 0, -size[2] / 2, size[0], size[1] - cut, size[2], EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)),
				// Its own growth, that a box without all its faces cannot be given.
				new PartPose((mirror ? -1 : 1) * (from[0] + size[0] / 2), 0, from[2] + size[2] / 2, 0, 0, 0, 1 + 2 * grow[0] / size[0], 1, 1 + 2 * grow[2] / size[2]));
	}

	/** @param bent 1 when he sits, 0 when he stands @return how far down the rest of him goes, in pixels */
	float pose(boolean used, float bent) {
		for (int i = 0; i < 2; i++) {
			whole[i].visible = !used;
			thighs[i].visible = used;
			if (!used) continue;
			float side = i == 0 ? 1 : -1;
			thighs[i].y += DOWN * bent;
			thighs[i].xRot = -1.24f * bent;
			thighs[i].yRot = 0.24f * side * bent;
			shins[i].xRot = (i == 0 ? 1.2f : 1.02f) * bent;
		}
		return DOWN * bent;
	}

	private static final float DOWN = 3.7f;
}
