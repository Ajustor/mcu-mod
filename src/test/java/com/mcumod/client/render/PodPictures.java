package com.mcumod.client.render;

import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Writes the very faces the game would draw at some moments of the Mark VII's arrival, for tools/preview_pod.py to draw them without the game.
 * Usage: see {@link PodPlatesTest#pictures}.
 */
final class PodPictures {

	/** Four corners in pixels, x, y, z, u, v each; and what it is painted with. */
	record Face(PodPlates.Skin skin, float[][] at, Vector3f normal) {
	}

	private PodPictures() {
	}

	/** The body as the sequence holds it. */
	static Matrix4f limb(Limb limb, float t) {
		float held = PodSequence.held(t), s = Math.signum(limb.x);
		Matrix4f at = new Matrix4f().translation(limb.x, limb.y, 0f);
		return switch (limb) {
			case RIGHT_ARM, LEFT_ARM -> at.rotateZ(-s * (0.05f + (PodSequence.arms(t) - 0.05f) * held));
			case RIGHT_LEG, LEFT_LEG -> at.rotateZ(-s * PodSequence.legs(t) * held);
			default -> at;
		};
	}

	/** Of somebody whose body does not turn: up is up there, or behind them if they fall, which no picture shows. */
	static PodRig.Load load(Set<SuitPiece> pieces) {
		return new PodRig.Load(pieces, new Vector3f(0f, -1f, 0f), 0f);
	}

	/** What the pod has in it, all of the suit unless the environment names less: MCU_POD_PIECES=HELMET,LEGS. */
	private static Set<SuitPiece> pieces() {
		String some = System.getenv("MCU_POD_PIECES");
		return some == null || some.isEmpty() ? EnumSet.allOf(SuitPiece.class) : Arrays.stream(some.split(",")).map(SuitPiece::valueOf).collect(Collectors.toCollection(() -> EnumSet.noneOf(SuitPiece.class)));
	}

	private static List<Face> faces(PodPlates plates, float t) {
		List<Face> faces = new ArrayList<>();
		if (t > PodSequence.LENGTH) { // the armour is worn like any other by then
			faces(plates, PodSequence.LENGTH).stream().filter(face -> face.skin() != PodPlates.Skin.POD).forEach(faces::add);
		}
		plates.draw(t, load(pieces()), limb -> limb(limb, t), (skin, piece, part, at) -> faces.addAll(faces(skin, part, at)));
		return faces;
	}

	static List<Face> faces(PodPlates.Skin skin, ModelPart part, Matrix4f at) {
		List<Face> faces = new ArrayList<>();
		PoseStack stack = new PoseStack();
		stack.mulPose(at);
		part.visit(stack, (pose, path, index, cube) -> {
			for (ModelPart.Polygon face : cube.polygons) {
				if (face == null) continue;
				float[][] corners = new float[face.vertices().length][];
				for (int i = 0; i < corners.length; i++) {
					ModelPart.Vertex v = face.vertices()[i];
					Vector3f p = pose.pose().transformPosition(new Vector3f(v.x(), v.y(), v.z()).div(16f)).mul(16f);
					corners[i] = new float[]{p.x, p.y, p.z, v.u(), v.v()};
				}
				faces.add(new Face(skin, corners, pose.pose().transformDirection(new Vector3f(face.normal())).normalize()));
			}
		});
		return faces;
	}

	static void write(Path folder, float... times) throws IOException {
		Files.createDirectories(folder);
		PodPlates plates = new PodPlates();
		StringBuilder out = new StringBuilder("{");
		for (float t : times) {
			out.append(out.length() > 1 ? ",\n" : "").append('"').append(t).append("\": {\"limbs\": {");
			for (Limb limb : Limb.values()) out.append(limb.ordinal() > 0 ? ", " : "").append('"').append(limb.name().toLowerCase(Locale.ROOT)).append("\": ").append(numbers(limb(limb, t).get(new float[16])));
			out.append("}, \"faces\": [");
			String next = "";
			for (Face face : faces(plates, t)) {
				float[] all = new float[face.at.length * 5];
				for (int i = 0; i < all.length; i++) all[i] = face.at[i / 5][i % 5];
				out.append(next).append("[").append(face.skin.ordinal()).append(", ").append(numbers(face.normal.x, face.normal.y, face.normal.z)).append(", ").append(numbers(all)).append("]");
				next = ",\n";
			}
			out.append("]}");
		}
		Files.writeString(folder.resolve("frames.json"), out.append("}\n"));
	}

	private static String numbers(float... all) {
		StringBuilder out = new StringBuilder("[");
		for (float one : all) out.append(out.length() > 1 ? "," : "").append(one);
		return out.append("]").toString();
	}
}
