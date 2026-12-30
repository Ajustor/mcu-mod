package com.mcumod.client.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mcumod.client.render.PodPictures.Face;
import com.mcumod.core.suit.CaseRig.Limb;
import com.mcumod.core.suit.PlatformRig;
import com.mcumod.core.suit.PodFlight;
import com.mcumod.core.suit.PodLaunch;
import com.mcumod.core.suit.PodRamp;
import com.mcumod.core.suit.PodRig;
import com.mcumod.core.suit.PodSequence;
import com.mcumod.core.suit.SuitPiece;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** The launch ramp against the pod that is really drawn on it, box by box, all the way up and down. */
class PodRampTest {

	private static final float PIXEL = 1f / 16f;
	private static final Set<SuitPiece> ALL = EnumSet.allOf(SuitPiece.class);
	private static final Map<String, List<Vector3f[]>> MODELS = new HashMap<>();

	private final PodPlates plates = new PodPlates();

	// ------------------------------------------------------------------------------------------------ the ramp

	/** The boxes of a model as the game reads them, eight corners each, in blocks: by x, then y, then z. */
	private static List<Vector3f[]> boxes(String model) {
		return MODELS.computeIfAbsent(model, name -> {
			List<Vector3f[]> all = new ArrayList<>();
			String path = "/assets/mcu/models/block/podstation/" + name + ".json";
			try (InputStream in = PodRampTest.class.getResourceAsStream(path)) {
				for (JsonElement one : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("elements")) all.add(corners(one.getAsJsonObject()));
			} catch (IOException e) {
				throw new IllegalStateException(path, e);
			}
			return all;
		});
	}

	private static Vector3f vector(JsonArray from) {
		return new Vector3f(from.get(0).getAsFloat(), from.get(1).getAsFloat(), from.get(2).getAsFloat()).mul(PIXEL);
	}

	private static Vector3f[] corners(JsonObject box) {
		Vector3f low = vector(box.getAsJsonArray("from")), high = vector(box.getAsJsonArray("to"));
		Matrix4f turn = new Matrix4f();
		if (box.has("rotation")) {
			JsonObject rotation = box.getAsJsonObject("rotation");
			Vector3f around = vector(rotation.getAsJsonArray("origin"));
			turn.translate(around).rotateY((float) Math.toRadians(rotation.get("angle").getAsFloat())).translate(around.negate());
		}
		Vector3f[] corners = new Vector3f[8];
		for (int i = 0; i < 8; i++) corners[i] = turn.transformPosition(new Vector3f((i & 1) == 0 ? low.x : high.x, (i & 2) == 0 ? low.y : high.y, (i & 4) == 0 ? low.z : high.z));
		return corners;
	}

	private static List<Vector3f[]> placed(String model, Matrix4f at) {
		return boxes(model).stream().map(box -> {
			Vector3f[] moved = new Vector3f[8];
			for (int i = 0; i < 8; i++) moved[i] = at.transformPosition(new Vector3f(box[i]));
			return moved;
		}).toList();
	}

	private static List<Vector3f[]> clamps(float t) {
		List<Vector3f[]> all = new ArrayList<>();
		PodRamp.clamps(t, (model, at) -> all.addAll(placed(model, at)));
		return all;
	}

	private static List<Vector3f[]> still() {
		List<Vector3f[]> all = new ArrayList<>();
		PodRamp.fixed((model, at) -> all.addAll(placed(model, at)));
		return all;
	}

	/** Points all over a box, a quarter of a pixel apart at most. */
	private static List<Vector3f> points(Vector3f[] box) {
		List<Vector3f> all = new ArrayList<>();
		int[] count = new int[3];
		for (int axis = 0; axis < 3; axis++) count[axis] = Math.max(1, (int) Math.ceil(box[0].distance(box[1 << axis]) * 16f * 4f));
		for (int i = 0; i <= count[0]; i++) for (int j = 0; j <= count[1]; j++) for (int k = 0; k <= count[2]; k++) {
			if (i > 0 && i < count[0] && j > 0 && j < count[1] && k > 0 && k < count[2]) continue;
			all.add(new Vector3f(box[0]).lerp(box[1], (float) i / count[0]).add(new Vector3f(box[2]).sub(box[0]).mul((float) j / count[1])).add(new Vector3f(box[4]).sub(box[0]).mul((float) k / count[2])));
		}
		return all;
	}

	// ------------------------------------------------------------------------------------------------ the pod

	/** One of its boxes, by the planes of its faces: the outside of each is where it is more than 0. */
	private record Solid(Vector3f[] normals, float[] far) {

		/** In blocks, less than 0 inside. */
		float outside(Vector3f p) {
			float most = -Float.MAX_VALUE;
			for (int i = 0; i < far.length; i++) most = Math.max(most, normals[i].dot(p) - far[i]);
			return most;
		}
	}

	/** Every box of the pod as it is drawn there. */
	private List<Solid> pod(Matrix4f hull) {
		List<Solid> all = new ArrayList<>();
		Matrix4f around = PodFlight.around(hull).scale(16f);
		plates.draw(0f, PodRig.Load.WHOLE, Set.of(), limb -> new Matrix4f(), (skin, piece, part, at) -> {
			PoseStack stack = new PoseStack();
			stack.mulPose(new Matrix4f(around).mul(at));
			part.visit(stack, (pose, path, index, cube) -> {
				List<Vector3f> normals = new ArrayList<>();
				List<Float> far = new ArrayList<>();
				for (ModelPart.Polygon face : cube.polygons) {
					if (face == null) continue;
					ModelPart.Vertex v = face.vertices()[0];
					Vector3f normal = pose.pose().transformDirection(new Vector3f(face.normal())).normalize();
					normals.add(normal);
					far.add(normal.dot(pose.pose().transformPosition(new Vector3f(v.x(), v.y(), v.z()).div(16f))));
				}
				float[] planes = new float[far.size()];
				for (int i = 0; i < planes.length; i++) planes[i] = far.get(i);
				all.add(new Solid(normals.toArray(Vector3f[]::new), planes));
			});
		});
		return all;
	}

	private static float outside(List<Solid> pod, Vector3f p) {
		float least = Float.MAX_VALUE;
		for (Solid solid : pod) least = Math.min(least, solid.outside(p));
		return least;
	}

	@Test
	void theClampsHoldThePodAndNeverGoThroughIt() {
		for (float t = 0f; t <= PodLaunch.CLEAR; t += t < PodLaunch.LIFT ? 0.25f : 0.5f) {
			List<Solid> pod = pod(PodFlight.above(t));
			assertTrue(pod.size() > 40, "all of the pod");
			for (Vector3f[] box : clamps(t)) for (Vector3f p : points(box)) {
				float out = outside(pod, p);
				assertTrue(out > -0.005f * PIXEL, "at " + t + ", " + -out * 16f + " pixels in the pod, at " + new Vector3f(p).mul(16f));
			}
		}
		List<Solid> pod = pod(PodRamp.pod());
		for (float height : new float[]{PodRamp.grip(true), PodRamp.grip(false)}) for (int side = -1; side <= 1; side += 2) {
			float least = Float.MAX_VALUE;
			for (Vector3f[] box : clamps(0f)) for (Vector3f p : points(box)) if (p.x * side > 0f && Math.abs(p.y - height) < 3f * PIXEL) least = Math.min(least, outside(pod, p));
			assertTrue(least < 0.15f * PIXEL, "that one holds nothing: " + least * 16f + " pixels away");
		}
	}

	@Test
	void openTheyLeaveRoomAroundIt() {
		List<Solid> pod = pod(PodRamp.pod());
		for (Vector3f[] box : clamps(PodLaunch.LIFT)) for (Vector3f p : points(box)) assertTrue(outside(pod, p) > PIXEL, "too close: " + new Vector3f(p).mul(16f));
	}

	@Test
	void theRampIsClearOfThePod() {
		List<Vector3f> near = still().stream().flatMap(box -> points(box).stream()).filter(p -> Math.hypot(p.x, p.z) < 12.5 * PIXEL).toList();
		assertTrue(near.size() > 1000, "its grid at least");
		for (float t : new float[]{0f, 20f, 24f, 28f, 32f, PodLaunch.CLEAR}) {
			List<Solid> pod = pod(PodFlight.above(t));
			for (Vector3f p : near) assertTrue(outside(pod, p) > 0.5f * PIXEL, "at " + t + ": " + new Vector3f(p).mul(16f));
		}
	}

	/** Two blocks by two, three high: nothing of it reaches into the wall beside it, clamps open or shut. */
	@Test
	void allOfItIsInItsBlocks() {
		List<Vector3f[]> all = new ArrayList<>(still());
		for (float t = 0f; t <= PodLaunch.LIFT; t += 0.5f) all.addAll(clamps(t));
		for (Vector3f[] box : all) for (Vector3f p : box) assertTrue(Math.abs(p.x) <= 1.0001f && Math.abs(p.z) <= 1.0001f && p.y >= -1e-4f && p.y <= 3.0001f, "out of it: " + new Vector3f(p).mul(16f));
	}

	// ------------------------------------------------------------------------------------------------ pictures

	/**
	 * Not a check: what tools/preview_podstation.py draws. Each part of the pod and of the suit once, then where each is at each tick, from the
	 * ramp to the end of the arrival, for somebody who stands thirty blocks in front of it with their back to it.
	 */
	@Test
	@EnabledIfEnvironmentVariable(named = "MCU_PODSTATION_PICTURES", matches = "1")
	void pictures() throws IOException {
		float p = PlatformRig.PIXEL;
		Matrix4f owner = new Matrix4f().translation(0f, 24f * p, -30f).scale(-p, -p, p);
		PodRig.Load load = PodPictures.load(ALL);
		int crossing = PodFlight.crossing(owner, load), begins = PodLaunch.CLEAR + crossing;
		Map<ModelPart, Integer> known = new IdentityHashMap<>();
		StringBuilder parts = new StringBuilder(), ticks = new StringBuilder();
		for (int tick = 0; tick <= begins + PodSequence.GONE; tick++) {
			float t = Math.max(0, tick - begins);
			boolean flies = tick < begins;
			Matrix4f hull = flies ? PodFlight.to(tick, crossing, owner, load, 1f) : PodRig.place(PodRig.Shell.HULL, t, owner, load), outer = (flies ? PodFlight.around(hull) : new Matrix4f(owner)).scale(16f);
			Function<Limb, Matrix4f> limbs = flies ? limb -> new Matrix4f() : limb -> PodPictures.limb(limb, t);
			List<String> pod = new ArrayList<>(), ramp = new ArrayList<>(), lights = new ArrayList<>(), body = new ArrayList<>();
			plates.draw(t, load, flies ? Set.of() : ALL, limbs, (skin, piece, part, at) -> {
				if (!known.containsKey(part)) {
					List<String> faces = new ArrayList<>();
					for (Face face : PodPictures.faces(skin, part, new Matrix4f())) faces.add(face(face));
					parts.append(known.isEmpty() ? "" : ",\n").append("{\"skin\": ").append(skin.ordinal()).append(", \"faces\": ").append(faces).append('}');
					known.put(part, known.size());
				}
				pod.add("[" + known.get(part) + row(new Matrix4f(outer).mul(at)) + "]");
			});
			float clock = Math.min(tick, begins); // its lamps go out with the suit
			PodRamp.clamps(clock, (model, at) -> ramp.add("[\"" + model + "\"" + row(at) + "]"));
			PodRamp.lights(clock, true, tick < PodLaunch.LIFT ? 0.8f : -1f, false, (model, at) -> lights.add("[\"" + model + "\"" + row(at) + "]"));
			for (Limb limb : Limb.values()) if (limb != Limb.CASE) body.add("\"" + limb.name().toLowerCase(Locale.ROOT) + "\": [" + row(new Matrix4f(owner).mul(PodPictures.limb(limb, t))).substring(2) + "]");
			ticks.append(tick == 0 ? "" : ",\n").append(String.format(Locale.ROOT, "{\"t\": %.1f, \"jets\": %.3f, \"smoke\": %.3f, ", t, flies ? PodLaunch.jets(tick) : PodSequence.jets(t), PodLaunch.smoke(tick)))
					.append("\"hull\": [").append(row(hull).substring(2)).append("], \"pod\": ").append(pod).append(", \"ramp\": ").append(ramp).append(", \"lights\": ").append(lights).append(", \"body\": {").append(String.join(", ", body)).append("}}");
		}
		List<String> fixed = new ArrayList<>();
		PodRamp.fixed((model, at) -> fixed.add("[\"" + model + "\"" + row(at) + "]"));
		Path folder = Path.of("build", "podstation");
		Files.createDirectories(folder);
		Files.writeString(folder.resolve("frames.json"), "{\"lift\": " + PodLaunch.LIFT + ", \"clear\": " + PodLaunch.CLEAR + ", \"begins\": " + begins + ", \"gone\": " + PodSequence.GONE
				+ ",\n\"fixed\": " + fixed + ",\n\"parts\": [" + parts + "],\n\"ticks\": [" + ticks + "]}\n");
	}

	/** Its normal, then its corners in pixels, x, y, z, u, v each. */
	private static String face(Face face) {
		StringBuilder out = new StringBuilder(String.format(Locale.ROOT, "[[%.4f, %.4f, %.4f]", face.normal().x, face.normal().y, face.normal().z));
		for (float[] v : face.at()) out.append(String.format(Locale.ROOT, ", [%.5f, %.5f, %.5f, %.6f, %.6f]", v[0] / 16f, v[1] / 16f, v[2] / 16f, v[3], v[4]));
		return out.append(']').toString();
	}

	private static String row(Matrix4f at) {
		StringBuilder out = new StringBuilder();
		for (int row = 0; row < 3; row++) for (int column = 0; column < 4; column++) out.append(String.format(Locale.ROOT, ", %.5f", at.get(column, row)));
		return out.toString();
	}
}
