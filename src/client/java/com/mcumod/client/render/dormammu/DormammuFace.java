package com.mcumod.client.render.dormammu;

import com.mcumod.McuMod;
import com.mcumod.client.render.GeometryUtil;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.dormammu.LoopRules;
import com.mcumod.phases.dormammu.LoopRules.Beat;
import com.mcumod.phases.dormammu.LoopRules.Kind;
import com.mcumod.phases.dormammu.LoopRules.Phase;
import com.mcumod.phases.dormammu.LoopView;
import com.mcumod.phases.dormammu.dark.DarkPlan;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Dormammu: a face as large as a hill, and nothing behind it. A relief made of small flat facets, on which ridges run like the
 * lines of a map: they follow the brows, the cheeks and the jaw, and never stop flowing. He shows what he is about to do: the eyes
 * flare before the gaze, the mouth opens before the breath, the ridges tighten when his hand closes.
 */
final class DormammuFace implements LoopFx.Presence {

	private static final int WIDE = 118, HIGH = 132, STRANDS = 46, JOINTS = 9;
	private static final double SPAN_X = 1.0, SPAN_Y = 1.12;
	private static final RenderType SOLID = RenderTypes.entityCutout(McuMod.id("textures/entity/dormammu/plain.png"));
	private static final float[] DEEP = {14, 7, 30}, MID = {78, 30, 146}, HOT = {200, 46, 180}, TIP = {255, 156, 216};
	/** Drawn smaller and as much nearer: it looks the same, and the haze of a short view does not swallow it. */
	private static final double NEARER = 0.7;
	/** Above the place kept for him, for his mouth to clear the edge of the islet. */
	private static final double RAISED = 9;
	/** How often it is worked out again, in ticks. */
	private static final double EVERY = 0.7;

	/** Of each corner: how far it stands out. Of each facet: its colour, 0 where there is none. */
	private final float[] out = new float[(WIDE + 1) * (HIGH + 1)];
	private final int[] colour = new int[WIDE * HIGH];
	static double spent;
	private double last = Double.NEGATIVE_INFINITY, flow;
	private float brow, mouth, tight, glare, there;

	@Override
	public void submit(LoopView view, double clock, Beat blow, Vec3 middle, PoseStack pose, SubmitNodeCollector collector) {
		long began = System.nanoTime();
		Minecraft mc = Minecraft.getInstance();
		double now = mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		if (Math.abs(now - last) >= EVERY) {
			live(view, clock, blow, Mth.clamp((float) (now - last), 0, 4));
			last = now;
			shape(view);
		}
		spent += (System.nanoTime() - began - spent) * 0.02;
		if (there < 0.02f) return;
		// Turns a little towards whoever looks at him, and sways.
		double size = DarkPlan.FACE_HIGH * NEARER, turn = Mth.clamp(-middle.x / 110, -0.3, 0.3) + 0.03 * Math.sin(now * 0.021);
		double cos = Math.cos(turn), sin = Math.sin(turn);
		Vec3 at = middle.add(0, RAISED + 1.1 * Math.sin(now * 0.033), -26 * (1 - there)).scale(NEARER);
		collector.submitCustomGeometry(pose, SOLID, (p, vc) -> {
			for (int j = 0; j < HIGH; j++) for (int i = 0; i < WIDE; i++) {
				int c = colour[j * WIDE + i];
				if (c == 0) continue;
				corner(p, vc, at, i, j + 1, size, cos, sin, c);
				corner(p, vc, at, i + 1, j + 1, size, cos, sin, c);
				corner(p, vc, at, i + 1, j, size, cos, sin, c);
				corner(p, vc, at, i, j, size, cos, sin, c);
			}
		});
		collector.submitCustomGeometry(pose, Paint.PLAIN, (p, vc) -> strands(p, vc, at, size, now));
	}

	private void corner(PoseStack.Pose p, VertexConsumer vc, Vec3 at, int i, int j, double size, double cos, double sin, int argb) {
		double x = (2.0 * i / WIDE - 1) * SPAN_X * size, y = (1 - 2.0 * j / HIGH) * SPAN_Y * size, z = out[j * (WIDE + 1) + i] * NEARER;
		Paint.corner(p, vc, at.x + x * cos + z * sin, at.y + y, at.z - x * sin + z * cos, 0.5f, 0.5f, argb, LightCoordsUtil.FULL_BRIGHT);
	}

	/** What is left of him around the face: strands that trail away into the dark. */
	private void strands(PoseStack.Pose p, VertexConsumer vc, Vec3 at, double size, double now) {
		for (int i = 0; i < STRANDS; i++) {
			double a = Math.PI * 2 * i / STRANDS + 0.09 * Math.sin(i * 5.1), wide = Math.cos(a) * 0.72, high = Math.sin(a) * 0.95;
			double longer = (0.42 + 0.42 * hash(i, 3)) * (0.75 + 0.25 * Math.max(0, Math.sin(a))) * (1 - 0.35 * tight) * there;
			Vec3 from = null;
			for (int k = 0; k <= JOINTS; k++) {
				double t = k / (double) JOINTS, wave = t * t * 0.17 * Math.sin(flow * 0.32 - t * 4.2 + i * 1.7);
				double out = 0.93 + longer * t;
				Vec3 to = at.add((wide * out - Math.sin(a) * wave) * size, (high * out + Math.cos(a) * wave + 0.10 * t * t) * size, (-1 - 9 * t) * NEARER);
				if (from != null) {
					float fade = (float) (1 - t) * there;
					GeometryUtil.beam(p, vc, from, to, 0.8 * (1.12 - t), 0.8 * (1.0 - t), RuneDisc.argb(i % 5 == 0 ? 0xE04AC0 : 0x7A38D8, 0.85f * fade), LightCoordsUtil.FULL_BRIGHT);
				}
				from = to;
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ what he feels

	private void live(LoopView view, double clock, Beat blow, float passed) {
		float tired = Mth.clamp(view.weary() / (float) LoopRules.WEARY, 0, 1);
		Kind kind = blow == null ? null : blow.kind();
		float ripe = blow == null ? 0 : blow.ripe(clock);
		boolean burns = blow != null && blow.isBurning(clock);
		boolean fights = view.phase() == Phase.LOOP;
		brow = toward(brow, fights ? kind == null ? 0.25f : 0.5f + 0.5f * ripe : view.phase() == Phase.BARGAIN ? -0.7f : 0, 0.10f * passed);
		mouth = toward(mouth, kind == Kind.BREATH ? burns ? 1 : 0.45f * ripe : view.phase() == Phase.REWIND ? 0.35f : 0, 0.13f * passed);
		tight = toward(tight, kind == Kind.GRIP ? burns ? 1 : ripe * 0.8f : LoopRules.closing(fights ? clock : 0), 0.10f * passed);
		glare = toward(glare, kind == Kind.GAZE ? burns ? 1 : ripe * 0.7f : view.phase() == Phase.BARGAIN ? -0.6f : -0.35f * tired, 0.16f * passed);
		there = switch (view.phase()) {
			case WAKING -> Mth.clamp((float) clock / Math.max(1, Phase.WAKING.lasts()), 0, 1);
			case GONE -> Math.max(0, there - 0.02f * passed);
			default -> toward(there, 1, 0.08f * passed);
		};
		// Time goes back: so do the ridges.
		flow += passed * (view.phase() == Phase.REWIND ? -0.55 : 0.05 * (1 - 0.5 * tired) + 0.06 * tight);
	}

	private static float toward(float from, float to, float step) {
		return from + (to - from) * Math.min(1, step);
	}

	// ------------------------------------------------------------------------------------------------ his face

	private void shape(LoopView view) {
		float cell = 2f * (float) SPAN_Y * DarkPlan.FACE_HIGH / HIGH, tired = Mth.clamp(view.weary() / (float) LoopRules.WEARY, 0, 1);
		// No row needs another: they are shared out.
		IntStream.rangeClosed(0, HIGH).parallel().forEach(j -> {
			Point point = new Point();
			for (int i = 0; i <= WIDE; i++) out[j * (WIDE + 1) + i] = point.at(x(i), y(j));
		});
		IntStream.range(0, HIGH).parallel().forEach(j -> row(j, new Point(), cell, tired));
	}

	private void row(int j, Point point, float cell, float tired) {
		for (int i = 0; i < WIDE; i++) {
			float x = x(i + 0.5f), y = y(j + 0.5f);
			point.at(x, y);
			float ragged = point.rim + 0.13f * (noise(x * 9, y * 9 - (float) flow * 0.8f) - 0.5f) + 0.10f * (hash(i, j) - 0.5f);
			if (ragged > there) {
				colour[j * WIDE + i] = 0;
				continue;
			}
			int k = j * (WIDE + 1) + i;
			float gx = (out[k + 1] + out[k + WIDE + 2] - out[k] - out[k + WIDE + 1]) / (2 * cell), gy = (out[k] + out[k + 1] - out[k + WIDE + 1] - out[k + WIDE + 2]) / (2 * cell);
			float n = Mth.invSqrt(gx * gx + gy * gy + 1);
			float lit = Math.max(0, (-gx * 0.252f - gy * 0.756f + 0.605f) * n), below = Math.max(0, (gx * 0.704f + gy * 0.503f + 0.503f) * n);
			colour[j * WIDE + i] = point.paint(lit, below, tired);
		}
	}

	private static float x(float i) {
		return (float) ((2 * i / WIDE - 1) * SPAN_X);
	}

	private static float y(float j) {
		return (float) ((1 - 2 * j / HIGH) * SPAN_Y);
	}

	/** What one point of the face is made of. */
	private final class Point {
		private float rim, ridge, eye, lips, socket;

		/** How far that point stands out, in blocks; x and y are counted in halves of his height. The rest is left in the fields. */
		float at(float x, float y) {
			float a = Math.abs(x), t = (float) flow;
			float wide = y > 0.1f ? 0.80f - 0.22f * square((y - 0.1f) / 0.9f) : 0.80f - 0.44f * (float) Math.pow(Math.min(1, (0.1f - y) / 1.1f), 1.7);
			rim = (float) Math.sqrt(square(x / wide) + Math.pow(Math.abs(y), 2.6));
			if (rim > 1.35f) {
				ridge = socket = 0;
				eye = lips = 9;
				return 0;
			}
			float z = 13 * Mth.sqrt(Math.max(0, 1 - rim * rim));
			z += (5 + 1.5f * brow) * bump((y - 0.27f - 0.30f * a + 0.07f * brow) / 0.085f) * Mth.clamp((0.72f - a) / 0.2f, 0, 1);
			float ex = a - 0.31f, ey = y - 0.115f, u = ex * 0.94f + ey * 0.34f, v = -ex * 0.34f + ey * 0.94f;
			socket = bump(Mth.sqrt(square(u / 0.25f) + square(v / 0.13f)));
			eye = Mth.sqrt(square(u / 0.155f) + square((v + 0.008f) / (0.052f * (1 - 0.25f * brow + 0.45f * glare))));
			z -= 7.5f * socket;
			z += 5.5f * bump(x / 0.085f) * Mth.clamp((0.26f - y) / 0.12f, 0, 1) * Mth.clamp((y + 0.24f) / 0.1f, 0, 1);
			z -= 3 * bump((a - 0.05f) / 0.035f) * bump((y + 0.215f) / 0.03f);
			z += 4 * bump((u - 0.06f) / 0.2f) * bump((v + 0.24f) / 0.10f);
			z -= 3.5f * bump((a - 0.50f) / 0.13f) * bump((y + 0.36f) / 0.2f);
			float my = -0.47f - 0.4f * a * a, gap = 0.022f + 0.13f * mouth;
			lips = Mth.sqrt(square(a / 0.33f) + square((y - my) / gap));
			z += 2.4f * bump((y - my - gap - 0.05f) / 0.05f) * bump(a / 0.3f) + 2.4f * bump((y - my + gap + 0.05f) / 0.05f) * bump(a / 0.26f);
			z -= (3 + 6 * mouth) * Mth.clamp(1.25f - lips, 0, 1);
			z += 3 * bump(Mth.sqrt(square(x / 0.17f) + square((y + 0.80f) / 0.10f)));
			float warp = noise(x * 3.1f + 7, y * 3.1f + t * 0.3f) * 1.5f + noise(x * 7, y * 7 - t * 0.45f) * 0.5f;
			float phase = z * (0.34f + 0.16f * tight) + warp * 1.9f + 3.4f * rim - t;
			ridge = (float) Math.pow(1 - 2 * Math.abs(phase - Mth.floor(phase) - 0.5f), 1.5);
			return z + ridge * (1.7f + 0.9f * tight) * Mth.clamp((1.2f - rim) * 4, 0, 1);
		}

		int paint(float lit, float below, float tired) {
			float k = Mth.clamp(ridge * 0.72f + lit * 0.62f - 0.27f - 0.55f * socket, 0, 1);
			float one = Math.min(1, k * 2), two = Math.max(0, k * 2 - 1), three = Mth.clamp((ridge - 0.82f) * 5, 0, 1) * Mth.clamp(lit * 1.5f - 0.35f, 0, 1);
			float eyes = 0.75f * (float) Math.exp(-Math.max(0, eye - 1) * (1.3f - 0.6f * Math.max(0, glare))) * (1 + 0.5f * Math.min(0, glare));
			float inside = Mth.clamp((1.04f - lips) * 2.2f, 0, 1) * Mth.clamp(mouth * 3, 0, 1), deeper = Mth.clamp(1 - lips, 0, 1);
			int argb = 0xFF;
			for (int i = 0; i < 3; i++) {
				float c = Mth.lerp(three, Mth.lerp(two, Mth.lerp(one, DEEP[i], MID[i]), HOT[i]), TIP[i]);
				c = (c + below * (i == 0 ? 10 : i == 1 ? 34 : 60)) * (0.5f + 0.7f * lit) * (1 - 0.35f * tired);
				c = Mth.lerp(eyes, c, i == 0 ? 255 : i == 1 ? 96 : 30);
				if (eye < 1) c = eye < 0.55f + 0.25f * glare ? i == 0 ? 255 : i == 1 ? 246 : 200 : i == 0 ? 255 : i == 1 ? 190 : 70;
				// A furnace, behind bars of the same stuff as the ridges.
				float fire = (i == 0 ? 200 + 55 * deeper : i == 1 ? 40 + 170 * deeper : 24 + 80 * deeper) * (0.25f + 0.75f * (1 - ridge * (1 - deeper * 0.6f)));
				c = Mth.lerp(inside, c, fire);
				argb = argb << 8 | Mth.clamp((int) c, 0, 255);
			}
			return argb;
		}
	}

	private static float square(float a) {
		return a * a;
	}

	private static float bump(float d) {
		return d > 3.2f || d < -3.2f ? 0 : (float) Math.exp(-d * d);
	}

	private static float hash(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535f;
	}

	private static float noise(float x, float y) {
		int i = Mth.floor(x), j = Mth.floor(y);
		float f = x - i, g = y - j;
		f = f * f * (3 - 2 * f);
		g = g * g * (3 - 2 * g);
		return Mth.lerp(g, Mth.lerp(f, hash(i, j), hash(i + 1, j)), Mth.lerp(f, hash(i, j + 1), hash(i + 1, j + 1)));
	}
}
