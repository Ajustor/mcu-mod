package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** What the platform really draws of the suits it is for, face by face. */
class PlatformPlatesTest {

	private static final List<String> SUITS = List.of("mark1", "mark2", "mark3", "mark4", "mark5", "mark6");
	/** Pixels. */
	private static final float GRAZE = 1.1f;
	private static final Set<SuitPiece> ALL = EnumSet.allOf(SuitPiece.class);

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

	private static List<Face> drawn(PlatformPlates plates, Load load, float t, Set<SuitPiece> pieces, boolean lining) {
		List<Face> faces = new ArrayList<>();
		plates.draw(load, t, pieces, (piece, inside, part, at) -> {
			if (lining || !inside) faces.addAll(faces(part, at));
		});
		return faces;
	}

	private static Vector3f corner(float[] v) {
		return new Vector3f(v[0], v[1], v[2]);
	}

	private static float area(List<Face> faces) {
		float all = 0f;
		for (Face face : faces) for (int i = 1; i + 1 < face.at.length; i++) {
			Vector3f a = corner(face.at[0]);
			all += corner(face.at[i]).sub(a).cross(corner(face.at[i + 1]).sub(a)).length() / 2f;
		}
		return all;
	}

	/** The same place on the same face, with the same pixels. */
	private static boolean isOn(float[] v, Face plate, Face closed) {
		if (plate.normal.dot(closed.normal) < 0.999f) return false;
		Vector3f from = corner(closed.at[0]), a = corner(closed.at[1]).sub(from), b = corner(closed.at[3]).sub(from), p = corner(v).sub(from);
		if (Math.abs(p.dot(closed.normal)) > 0.001f) return false;
		float s = p.dot(a) / a.lengthSquared(), r = p.dot(b) / b.lengthSquared();
		if (s < -0.01f || s > 1.01f || r < -0.01f || r > 1.01f) return false;
		for (int k = 3; k < 5; k++) if (Math.abs(closed.at[0][k] + s * (closed.at[1][k] - closed.at[0][k]) + r * (closed.at[3][k] - closed.at[0][k]) - v[k]) > 0.002f) return false;
		return true;
	}

	/** What tools/preview_platform.py draws of the suits: each box once, then where it is at each half beat. */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_PLATFORM_PICTURES", matches = "1")
	void pictures() throws IOException {
		Path folder = Path.of("build", "platform");
		Files.createDirectories(folder);
		for (String id : new String[]{"mark1", "mark3"}) {
			PlatformPlates plates = new PlatformPlates(id, id.equals("mark1"));
			Map<ModelPart, Integer> boxes = new IdentityHashMap<>();
			StringBuilder parts = new StringBuilder(), beats = new StringBuilder();
			for (int i = 0; i <= 2 * PlatformRig.ASLEEP; i++) {
				beats.append(i > 0 ? ",\n[" : "[");
				boolean[] more = {false};
				for (Load load : Load.values()) plates.draw(load, i / 2f, ALL, (piece, inside, part, at) -> {
					if (!boxes.containsKey(part)) {
						parts.append(boxes.isEmpty() ? "" : ",\n").append("{\"lining\": ").append(inside).append(", \"faces\": ").append(written(faces(part, new Matrix4f()))).append('}');
						boxes.put(part, boxes.size());
					}
					beats.append(more[0] ? ", [" : "[").append(boxes.get(part));
					for (int row = 0; row < 3; row++) for (int column = 0; column < 4; column++) beats.append(String.format(Locale.ROOT, ", %.5f", at.get(column, row)));
					beats.append(']');
					more[0] = true;
				});
				beats.append(']');
			}
			Files.writeString(folder.resolve(id + ".json"), "{\"parts\": [" + parts + "],\n\"beats\": [" + beats + "]}\n");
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

	@Test
	void theLastFrameIsTheSuitAsItIsWorn() {
		for (String id : SUITS) {
			PlatformPlates plates = new PlatformPlates(id, id.equals("mark1"));
			for (float t : new float[]{PlatformRig.DONE, PlatformRig.ASLEEP}) for (SuitPiece piece : SuitPiece.values()) {
				ModelPart root = SuitModelLoader.load(id, PlatformPlates.slot(piece)).bakeRoot();
				List<Face> closed = new ArrayList<>(), now = new ArrayList<>();
				for (String name : new String[]{"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"}) {
					ModelPart limb = root.getChild(name);
					Matrix4f arm = name.endsWith("arm") ? PlatformRig.arm(name.startsWith("right") ? 1 : -1, t) : new Matrix4f();
					closed.addAll(faces(limb, arm.mul(PlatformPlates.standing())));
				}
				for (Load load : Load.values()) now.addAll(drawn(plates, load, t, EnumSet.of(piece), true));
				assertEquals(area(closed), area(now), area(closed) * 1e-3f, id + " " + piece + ": all of it");
				for (Face face : now) for (float[] v : face.at) assertTrue(closed.stream().anyMatch(one -> isOn(v, face, one)), id + " " + piece + ": a corner the worn suit does not have");
			}
		}
	}

	/**
	 * The breastplate comes from behind with its doors open. Their thickness goes by where the shoulders are, whatever the arms do: held where
	 * they are, they are grazed by a pixel or so, no more.
	 */
	@Test
	void theBreastplateOnlyGrazesTheRaisedArms() {
		TreeMap<String, String> worst = new TreeMap<>();
		float p = PlatformRig.PIXEL;
		for (String id : SUITS) {
			PlatformPlates plates = new PlatformPlates(id, id.equals("mark1"));
			float deepest = 0f;
			for (float t = Load.TORSO.taken; t <= Load.TORSO.shut; t += 0.5f) for (Face face : drawn(plates, Load.TORSO, t, ALL, false)) for (int side = -1; side <= 1; side += 2) {
				Matrix4f into = PlatformRig.arm(side, t).invert();
				for (int i = 0; i <= 6; i++) for (int k = 0; k <= 6; k++) {
					Vector3f a = corner(face.at[0]).lerp(corner(face.at[1]), i / 6f), b = corner(face.at[3]).lerp(corner(face.at[2]), i / 6f), q = into.transformPosition(a.lerp(b, k / 6f)).div(p);
					float x = q.x * side;
					// Below the shoulder itself, which the breastplate goes around.
					float in = Math.min(Math.min(x - 4.5f, 8f - x), Math.min(Math.min(q.y - 12f, 20f - q.y), 2f - Math.abs(q.z)));
					if (in > Math.max(deepest, GRAZE)) {
						deepest = in;
						worst.put(id, id + ": " + in + " pixels deep at " + t + ", at " + q);
					}
				}
			}
		}
		assertTrue(worst.isEmpty(), () -> String.join("\n", worst.values()));
	}
}
