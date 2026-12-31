package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.core.suit.LineRig;
import com.mcumod.core.suit.LineSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.core.suit.WorkshopArm;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** What the production line really draws of the suits it makes, face by face. */
class LinePlatesTest {

	private static final List<String> SUITS = List.of("mark2", "mark3", "mark4", "mark5", "mark6", "mark7", "mark8", "mark9", "mark10", "mark39", "mark42", "mark43", "mark44", "war_machine", "mark45", "mark46", "mark47");

	/** Corners in blocks, x, y, z, u, v each. */
	private record Face(float[][] at, Vector3f normal) {
	}

	private static List<Face> faces(ModelPart part, Matrix4f at) {
		List<Face> faces = new ArrayList<>();
		PoseStack stack = new PoseStack();
		stack.mulPose(at);
		part.visit(stack, (pose, path, index, cube) -> {
			for (ModelPart.Polygon face : cube.polygons) {
				if (face == null) continue;
				float[][] corners = new float[face.vertices().length][];
				for (int i = 0; i < corners.length; i++) {
					ModelPart.Vertex v = face.vertices()[i];
					Vector3f p = pose.pose().transformPosition(new Vector3f(v.x(), v.y(), v.z()).div(16f));
					corners[i] = new float[]{p.x, p.y, p.z, v.u(), v.v()};
				}
				faces.add(new Face(corners, pose.pose().transformDirection(new Vector3f(face.normal())).normalize()));
			}
		});
		return faces;
	}

	private static List<Face> drawn(LinePlates plates, SuitPiece piece, float t) {
		List<Face> faces = new ArrayList<>();
		plates.draw(piece, t, (which, part, at) -> faces.addAll(faces(part, at)));
		return faces;
	}

	/** To the nearest point of a face. */
	private static float gap(Vector3f point, Face face) {
		Vector3f from = new Vector3f(face.at[0][0], face.at[0][1], face.at[0][2]), a = new Vector3f(face.at[1][0], face.at[1][1], face.at[1][2]).sub(from), b = new Vector3f(face.at[3][0], face.at[3][1], face.at[3][2]).sub(from);
		Vector3f p = new Vector3f(point).sub(from);
		float s = Math.clamp(p.dot(a) / Math.max(1e-9f, a.lengthSquared()), 0f, 1f), r = Math.clamp(p.dot(b) / Math.max(1e-9f, b.lengthSquared()), 0f, 1f);
		return p.distance(a.mul(s).add(b.mul(r)));
	}

	/** On the stand, every face is that of the closed armour, in the same place with the same pixels. */
	@Test
	void whatIsOnTheStandIsTheSuitAsItIsWorn() {
		for (String id : SUITS) {
			LinePlates plates = new LinePlates(id);
			for (SuitPiece piece : SuitPiece.values()) {
				List<Face> closed = faces(SuitModelLoader.load(id, PlatformPlates.slot(piece)).bakeRoot(), LineRig.stand().mul(PlatformPlates.standing()));
				for (float t : new float[]{LineRig.PLACED, LineSequence.TICKS}) {
					List<Face> now = drawn(plates, piece, t);
					assertEquals(closed.size(), now.size(), id + " " + piece);
					for (Face face : now) assertTrue(closed.stream().anyMatch(one -> same(one, face)), id + " " + piece + ": a face the suit does not have");
				}
			}
		}
	}

	private static boolean same(Face one, Face two) {
		for (int i = 0; i < one.at.length; i++) for (int k = 0; k < 5; k++) if (Math.abs(one.at[i][k] - two.at[i][k]) > 1e-3f) return false;
		return true;
	}

	/** The tools are told where to go for all suits at once: they must meet metal on each. */
	@Test
	void theToolsTouchEverySuit() {
		TreeMap<String, String> worst = new TreeMap<>();
		for (String id : SUITS) {
			LinePlates plates = new LinePlates(id);
			for (SuitPiece piece : SuitPiece.values()) for (int touch = 0; touch < LineRig.TOUCHES; touch++) {
				float t = LineRig.at(touch) + 2f, least = Float.MAX_VALUE;
				Vector3f tip = LineRig.arm(plates.size, piece, LineRig.arm(touch), t).bones().tip();
				for (Face face : drawn(plates, piece, t)) least = Math.min(least, gap(tip, face) / LineRig.PIXEL);
				if (least > 1.2f) worst.put(id + piece + touch, id + " " + piece + " " + touch + ": " + least + " pixels away");
			}
		}
		assertTrue(worst.isEmpty(), () -> String.join("\n", worst.values()));
	}

	/** Nor through the plates still held out, on any suit, but for a graze of less than half a pixel: LineRigTest only knows closed pieces of simple shapes. */
	@Test
	void theArmsStayOutOfThePlates() {
		TreeMap<String, String> worst = new TreeMap<>();
		Map<String, Float> deepest = new HashMap<>();
		for (String id : SUITS) {
			LinePlates plates = new LinePlates(id);
			for (SuitPiece piece : SuitPiece.values()) for (float t = 116f; t <= 284f; t += 1f) {
				List<Face> faces = drawn(plates, piece, t);
				for (int arm = 0; arm < 2; arm++) {
					WorkshopArm b = LineRig.arm(plates.size, piece, arm, t).bones();
					float upper = through(b.foot(), b.elbow(), 0.055f, faces), fore = through(b.elbow(), b.wrist(), 0.045f, faces), gap = Math.min(upper, fore);
					String what = id + " " + piece + " " + arm;
					if (gap >= deepest.getOrDefault(what, -0.4f * LineRig.PIXEL - 0.002f)) continue;
					deepest.put(what, gap);
					worst.put(what, what + (upper < fore ? " upper " : " fore ") + gap + " at " + t);
				}
			}
		}
		assertTrue(worst.isEmpty(), () -> String.join("\n", worst.values()));
	}

	private static float through(Vector3f a, Vector3f b, float thick, List<Face> faces) {
		float least = Float.MAX_VALUE;
		for (int i = 0; i <= 16; i++) {
			Vector3f p = new Vector3f(a).lerp(b, i / 16f);
			for (Face face : faces) least = Math.min(least, gap(p, face));
		}
		return least - thick;
	}

	/** Every plate is held apart, then shut; and what the machine is said to take, 5 blocks by 2 and 2.6 high, is enough for all of them. */
	@Test
	void everyPieceFitsTheMachine() {
		TreeMap<String, String> worst = new TreeMap<>();
		for (String id : SUITS) {
			LinePlates plates = new LinePlates(id);
			for (SuitPiece piece : SuitPiece.values()) for (float t = LineRig.DRAWN; t <= LineSequence.TICKS; t += 1f) for (Face face : drawn(plates, piece, t)) for (float[] v : face.at) {
				if (Math.abs(v[0]) > 2.55f || Math.abs(v[2]) > 1f || v[1] > LineRig.BEAM || v[1] < LineRig.FEET - 0.02f) worst.putIfAbsent(id + piece, id + " " + piece + " at " + t + ": " + v[0] + ", " + v[1] + ", " + v[2]);
			}
		}
		assertTrue(worst.isEmpty(), () -> String.join("\n", worst.values()));
	}

	/** What tools/preview_line.py draws of the suits: each box once, then where it is at each tick of each piece. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_LINE_PICTURES", matches = ".+")
	void pictures() throws IOException {
		Path folder = Path.of("build", "line");
		Files.createDirectories(folder);
		for (String id : new String[]{"mark3", "mark43", "mark44"}) {
			LinePlates plates = new LinePlates(id);
			Map<ModelPart, Integer> boxes = new IdentityHashMap<>();
			StringBuilder parts = new StringBuilder(), pieces = new StringBuilder();
			for (SuitPiece piece : SuitPiece.values()) {
				pieces.append(piece == SuitPiece.BOOTS ? "" : ",\n").append('"').append(piece.name().toLowerCase(Locale.ROOT)).append("\": [");
				for (int t = 0; t <= LineSequence.TICKS; t++) {
					pieces.append(t > 0 ? ",\n[" : "[");
					boolean[] more = {false};
					plates.draw(piece, t, (which, part, at) -> {
						if (!boxes.containsKey(part)) {
							parts.append(boxes.isEmpty() ? "" : ",\n").append(written(faces(part, new Matrix4f())));
							boxes.put(part, boxes.size());
						}
						pieces.append(more[0] ? ", [" : "[").append(boxes.get(part));
						for (int row = 0; row < 3; row++) for (int column = 0; column < 4; column++) pieces.append(String.format(Locale.ROOT, ", %.5f", at.get(column, row)));
						pieces.append(']');
						more[0] = true;
					});
					pieces.append(']');
				}
				pieces.append(']');
			}
			Files.writeString(folder.resolve(id + ".json"), "{\"parts\": [" + parts + "],\n" + pieces + "}\n");
		}
	}

	private static String written(List<Face> faces) {
		StringBuilder out = new StringBuilder("[");
		for (Face face : faces) {
			out.append(out.length() > 1 ? ", [" : "[").append(String.format(Locale.ROOT, "[%.4f, %.4f, %.4f]", face.normal.x, face.normal.y, face.normal.z));
			for (float[] v : face.at) out.append(String.format(Locale.ROOT, ", [%.5f, %.5f, %.5f, %.6f, %.6f]", v[0], v[1], v[2], v[3], v[4]));
			out.append(']');
		}
		return out.append(']').toString();
	}
}
