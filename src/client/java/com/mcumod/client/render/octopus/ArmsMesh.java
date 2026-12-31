package com.mcumod.client.render.octopus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mcumod.McuMod;
import com.mcumod.client.anim.ReactorTapView;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.octopus.ArmChain;
import com.mcumod.phases.octopus.ArmClaw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The boxes of the harness and of the arms (tools/gen_octopus.py), written straight into one buffer for a whole wearer: 48 links, and up to
 * 350 when they carry him high, would be too many models to draw one by one. In pixels: the caller scales.
 */
final class ArmsMesh {

	private static final String PICTURE = "textures/entity/suit/octopus_arms";
	private static final RenderType SOLID = RenderTypes.entityCutoutCull(McuMod.id(PICTURE + ".png")), LIGHT = RenderTypes.entityTranslucentEmissive(McuMod.id(PICTURE + "_emissive.png"));
	/** An arm gets thinner towards its claw, by that much. */
	private static final float TAPER = 0.3f;
	/** Blocks from the eye: further, no rings and only the outside of a link; and twice as far, four links of a long arm are drawn as one, two in between. */
	private static final float DETAILS = 24f;
	/** Around a light: how far down the palm it is, how wide its glow, how much nearer to the eye it is drawn for the fingers not to cut it, all in pixels; and how strong. */
	private static final float LAMP = 1.8f, WIDE = 4.8f, NEARER = 6f, SOFT = 0.24f;
	private static final int AMBER = 0xFFB242, RED = 0xFF3A22;
	private static ArmsMesh loaded;

	/** Four corners each: where it is and its place on the picture; then which way it looks. */
	private record Quads(float[] corners, float[] normals) {
		private static final int CORNER = 5;
	}

	private final Quads link, shell, ring, wrist, light, finger, nail;
	private final Quads spine, beltBack, beltFront, beltRight, beltLeft, strapFront, strapFrontRight, strapTop, strapTopRight, strapBack, strapBackRight;
	private final Matrix4f at = new Matrix4f();
	private final Quaternionf turn = new Quaternionf();
	private final Vector3f point = new Vector3f(), scratch = new Vector3f(), along = new Vector3f(), past = new Vector3f();
	private final Quaternionf bent = new Quaternionf();
	/** The arm being drawn, if its claw is going through the harness, or null. */
	private ArmChain drawnIn;

	static ArmsMesh get() {
		return loaded == null ? loaded = new ArmsMesh() : loaded;
	}

	private ArmsMesh() {
		JsonObject json = SuitModelLoader.read("/assets/mcu/suit_models/octopus_arms.json"), parts = json.getAsJsonObject("slots").getAsJsonObject("chest");
		JsonArray size = json.getAsJsonArray("texture_size");
		float wide = size.get(0).getAsFloat(), high = size.get(1).getAsFloat();
		link = quads(parts.getAsJsonArray("link"), 0, false, wide, high);
		shell = quads(parts.getAsJsonArray("link"), 1, false, wide, high); // without what is inside
		ring = quads(parts.getAsJsonArray("ring"), 0, false, wide, high);
		wrist = quads(parts.getAsJsonArray("wrist"), 0, false, wide, high);
		light = quads(parts.getAsJsonArray("light"), 0, false, wide, high);
		finger = quads(parts.getAsJsonArray("finger"), 0, false, wide, high);
		nail = quads(parts.getAsJsonArray("nail"), 0, false, wide, high);
		spine = quads(parts.getAsJsonArray("spine"), 0, false, wide, high);
		beltBack = quads(parts.getAsJsonArray("belt_back"), 0, false, wide, high);
		beltFront = quads(parts.getAsJsonArray("belt_front"), 0, false, wide, high);
		beltLeft = quads(parts.getAsJsonArray("belt_side"), 0, false, wide, high);
		beltRight = quads(parts.getAsJsonArray("belt_side"), 0, true, wide, high);
		strapFront = quads(parts.getAsJsonArray("strap_front"), 0, false, wide, high);
		strapFrontRight = quads(parts.getAsJsonArray("strap_front"), 0, true, wide, high);
		strapTop = quads(parts.getAsJsonArray("strap_top"), 0, false, wide, high);
		strapTopRight = quads(parts.getAsJsonArray("strap_top"), 0, true, wide, high);
		strapBack = quads(parts.getAsJsonArray("strap_back"), 0, false, wide, high);
		strapBackRight = quads(parts.getAsJsonArray("strap_back"), 0, true, wide, high);
	}

	// ------------------------------------------------------------------------------------------------ out of the file

	private static Quads quads(JsonArray boxes, int first, boolean mirror, float wide, float high) {
		List<float[]> corners = new ArrayList<>(), normals = new ArrayList<>();
		for (int i = first; i < boxes.size(); i++) box(boxes.get(i), mirror, wide, high, corners, normals);
		float[] all = new float[corners.size() * Quads.CORNER], ways = new float[normals.size() * 3];
		for (int i = 0; i < corners.size(); i++) System.arraycopy(corners.get(i), 0, all, i * Quads.CORNER, Quads.CORNER);
		for (int i = 0; i < normals.size(); i++) System.arraycopy(normals.get(i), 0, ways, i * 3, 3);
		return new Quads(all, ways);
	}

	/** The picture around the box as on any model of the game. */
	private static void box(JsonElement element, boolean mirror, float wide, float high, List<float[]> corners, List<float[]> normals) {
		JsonObject box = element.getAsJsonObject();
		Vector3f from = vector(box, "from"), size = vector(box, "size"), grow = vector(box, "grow"), rotation = vector(box, "rotation").mul((float) Math.PI / 180f);
		Matrix3f turn = new Matrix3f().rotationZYX(rotation.z, rotation.y, rotation.x);
		Vector3f middle = new Vector3f(size).div(2f).add(from);
		JsonArray uv = box.getAsJsonArray("uv");
		float u0 = uv.get(0).getAsFloat(), v0 = uv.get(1).getAsFloat(), w = size.x, h = size.y, d = size.z;
		float[][] places = {{d, d, w, h}, {2 * d + w, d, w, h}, {0, d, d, h}, {d + w, d, d, h}, {d, 0, w, d}, {d + w, 0, w, d}};
		for (int face = 0; face < 6; face++) {
			Vector3f[] at = new Vector3f[4];
			float[][] place = new float[4][];
			for (int i = 0; i < 4; i++) {
				float a = i == 1 || i == 2 ? 1 : 0, b = i < 2 ? 0 : 1;
				Vector3f p = switch (face) {
					case 0 -> new Vector3f(a, b, 0); // front
					case 1 -> new Vector3f(1 - a, b, 1);
					case 2 -> new Vector3f(0, b, 1 - a); // right
					case 3 -> new Vector3f(1, b, a);
					case 4 -> new Vector3f(a, 0, 1 - b); // top
					default -> new Vector3f(a, 1, 1 - b);
				};
				p.sub(0.5f, 0.5f, 0.5f).mul(size.x + 2 * grow.x, size.y + 2 * grow.y, size.z + 2 * grow.z);
				at[i] = turn.transform(p).add(middle);
				if (mirror) at[i].x *= -1;
				place[i] = new float[]{(u0 + places[face][0] + a * places[face][2]) / wide, (v0 + places[face][1] + b * places[face][3]) / high};
			}
			Vector3f normal = turn.transform(new Vector3f(face == 2 ? -1 : face == 3 ? 1 : 0, face == 4 ? -1 : face == 5 ? 1 : 0, face == 0 ? -1 : face == 1 ? 1 : 0));
			if (mirror) normal.x *= -1;
			normals.add(new float[]{normal.x, normal.y, normal.z});
			boolean turned = new Vector3f(at[1]).sub(at[0]).cross(new Vector3f(at[2]).sub(at[1])).dot(normal) < 0; // always seen from outside
			for (int i = 0; i < 4; i++) {
				int k = turned ? 3 - i : i;
				corners.add(new float[]{at[k].x, at[k].y, at[k].z, place[k][0], place[k][1]});
			}
		}
	}

	private static Vector3f vector(JsonObject box, String key) {
		if (!box.has(key)) return new Vector3f();
		JsonArray all = box.getAsJsonArray(key);
		return new Vector3f(all.get(0).getAsFloat(), all.get(1).getAsFloat(), all.get(2).getAsFloat());
	}

	// ------------------------------------------------------------------------------------------------ into the buffer

	/** @param pose that of the trunk, in pixels from the neck */
	void submit(ArmsFrame frame, PoseStack pose, SubmitNodeCollector collector, int lightAround, int overlay) {
		float pixel = pose.last().pose().getScale(scratch).y;
		boolean flat = pixel > 1f; // on a screen: all of it is as near, and nothing is where the eye is
		collector.submitCustomGeometry(pose, SOLID, (p, vc) -> {
			if (frame.fit != null) harness(frame.fit, p, vc, lightAround, overlay);
			for (int arm = 0; arm < frame.count; arm++) if (frame.shown[arm]) arm(frame, arm, flat, p, vc, lightAround, overlay);
		});
		if (!frame.lit()) return;
		collector.order(1).submitCustomGeometry(pose, LIGHT, (p, vc) -> {
			for (int arm = 0; arm < frame.count; arm++) {
				if (!frame.shown[arm] || frame.glow[arm] <= 0.02f) continue;
				drawnIn = frame.goesIn[arm] ? frame.chains[arm] : null;
				hand(frame, arm);
				write(light, p, vc, LightCoordsUtil.FULL_BRIGHT, overlay, tint(frame.glow[arm], frame.anger[arm]));
			}
			drawnIn = null;
		});
		if (frame.halo && !flat) halo(frame, pose, pixel, collector);
	}

	/** The glow of a reactor, small, around each light. */
	private void halo(ArmsFrame frame, PoseStack pose, float pixel, SubmitNodeCollector collector) {
		Vector3f eye = pose.last().pose().invert(at).getTranslation(new Vector3f());
		for (int arm = 0; arm < frame.count; arm++) {
			if (!frame.shown[arm] || frame.glow[arm] <= 0.02f) continue;
			hand(frame, arm);
			at.transformPosition(point.set(0f, LAMP, 0f));
			float far = scratch.set(eye).sub(point).length(), nearer = NEARER / far;
			if (far * pixel > DETAILS || nearer > 0.5f) continue;
			scratch.div(far);
			RuneDisc.submit(collector.order(1), pose, ReactorTapView.HALO, new Vec3(scratch).scale(NEARER).add(point.x, point.y, point.z), new Vec3(scratch), WIDE * (1f - nearer), 0,
					RuneDisc.argb(tint(1f, frame.anger[arm]), SOFT * Math.min(1f, frame.glow[arm])));
		}
	}

	private static int tint(float glow, float anger) {
		int colour = (int) (255 * Math.min(1f, glow)) << 24;
		for (int shift = 0; shift <= 16; shift += 8) {
			int a = AMBER >> shift & 0xFF, b = RED >> shift & 0xFF;
			colour |= (int) (a + (b - a) * anger) << shift;
		}
		return colour;
	}

	private void harness(HarnessFit fit, PoseStack.Pose p, VertexConsumer vc, int light, int overlay) {
		at.translation(0f, 0f, fit.back());
		write(spine, p, vc, light, overlay, -1);
		write(beltBack, p, vc, light, overlay, -1);
		write(strapBack, p, vc, light, overlay, -1);
		write(strapBackRight, p, vc, light, overlay, -1);
		at.translation(0f, 0f, -fit.front());
		write(beltFront, p, vc, light, overlay, -1);
		write(strapFront, p, vc, light, overlay, -1);
		write(strapFrontRight, p, vc, light, overlay, -1);
		at.translation(fit.side(), 0f, 0f);
		write(beltLeft, p, vc, light, overlay, -1);
		at.translation(-fit.side(), 0f, 0f);
		write(beltRight, p, vc, light, overlay, -1);
		at.translation(0f, -fit.top(), (fit.back() - fit.front()) / 2f).scale(1f, 1f, (fit.back() + fit.front() + 0.8f) / 5f);
		write(strapTop, p, vc, light, overlay, -1);
		write(strapTopRight, p, vc, light, overlay, -1);
	}

	/** From the claw to the harness, which is where links come and go. */
	private void arm(ArmsFrame frame, int arm, boolean flat, PoseStack.Pose p, VertexConsumer vc, int light, int overlay) {
		ArmChain chain = frame.chains[arm];
		int whole = chain.hidden > 0f ? chain.links - 1 : chain.links;
		for (int k = 0, many; k < chain.links && !(chain.links == 1 && chain.hidden >= ArmChain.PITCH); k += many) {
			int i = chain.links - 1 - k;
			float far = flat ? 0f : p.pose().transformPosition(chain.joint(i, point)).length();
			many = chain.links <= ArmChain.LINKS || far <= DETAILS ? 1 : far <= 2 * DETAILS || k % 4 != 0 ? 2 : 4;
			while (many > 1 && (k % many != 0 || k + many > whole)) many /= 2;
			float thin = 1f - TAPER * Math.max(0, ArmChain.LINKS - 1 - k) / (ArmChain.LINKS - 1), longer = 1f;
			int from = i + 1 - many;
			chain.turned(from, turn);
			chain.joint(from, point);
			if (many > 1) { // straight from the first of them to the last
				longer = chain.joint(i + 1, scratch).sub(point).length() / ArmChain.PITCH;
				turn.premul(bent.rotationTo(turn.transform(along.set(0f, 1f, 0f)), scratch.normalize()));
			}
			at.translationRotate(point.x, point.y, point.z, turn).scale(thin, longer, thin);
			float cut = i == 0 && chain.hidden > 0f ? chain.hidden : Float.NEGATIVE_INFINITY;
			write(far > DETAILS && many == 1 ? shell : link, p, vc, light, overlay, -1, cut);
			if (k % 3 == 0 && far <= DETAILS) write(ring, p, vc, light, overlay, -1, cut);
		}
		if (!frame.claw[arm]) return;
		drawnIn = frame.goesIn[arm] ? chain : null;
		hand(frame, arm);
		write(wrist, p, vc, light, overlay, -1);
		for (int i = 0; i < ArmClaw.FINGERS; i++) {
			hand(frame, arm);
			at.rotateY(i * (float) (2 * Math.PI) / ArmClaw.FINGERS).translate(0f, ArmClaw.KNUCKLE, ArmClaw.SPREAD).rotateX(frame.first[arm]);
			write(finger, p, vc, light, overlay, -1);
			at.translate(0f, ArmClaw.FIRST, 0f).rotateX(frame.second[arm]);
			write(nail, p, vc, light, overlay, -1);
		}
		drawnIn = null;
	}

	private void hand(ArmsFrame frame, int arm) {
		float[] joints = frame.chains[arm].joints;
		int end = 3 * frame.chains[arm].links;
		at.translationRotate(joints[end], joints[end + 1], joints[end + 2], frame.hands[arm]);
	}

	private void write(Quads quads, PoseStack.Pose p, VertexConsumer vc, int light, int overlay, int colour) {
		write(quads, p, vc, light, overlay, colour, Float.NEGATIVE_INFINITY);
	}

	/** @param cut nothing of it shows before that, along itself: the rest is still in the harness */
	private void write(Quads quads, PoseStack.Pose p, VertexConsumer vc, int light, int overlay, int colour, float cut) {
		float[] c = quads.corners, n = quads.normals;
		for (int q = 0; q < n.length / 3; q++) {
			at.transformDirection(scratch.set(n[3 * q], n[3 * q + 1], n[3 * q + 2])).normalize();
			for (int i = 0; i < 4; i++) {
				int k = (4 * q + i) * Quads.CORNER;
				at.transformPosition(point.set(c[k], Math.max(cut, c[k + 1]), c[k + 2]));
				if (drawnIn != null && past.set(point).sub(drawnIn.socket).dot(drawnIn.exit) < 0f) point.set(drawnIn.socket); // the hand narrows into the hole it goes through
				vc.addVertex(p, point.x, point.y, point.z).setColor(colour).setUv(c[k + 3], c[k + 4]).setOverlay(overlay).setLight(light).setNormal(p, scratch.x, scratch.y, scratch.z);
			}
		}
	}
}
