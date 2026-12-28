package com.mcumod.client.fx;

import com.mcumod.McuMod;
import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.render.RuneDisc;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Short-lived glowing beams (repulsor, unibeam, lightning, spells): a white core inside a coloured halo. */
public final class BeamRenderer {

	private static final RenderType GLOW = RenderTypes.eyes(McuMod.id("textures/entity/beam.png"));
	/** Not light but paint: read as well against the sky. */
	private static final RenderType PAINT = RenderTypes.debugQuads();
	private static final List<Beam> BEAMS = new ArrayList<>();

	private record Beam(Vec3 from, Vec3 to, int rgb, float width, long start, int life) {
	}

	private BeamRenderer() {
	}

	public static void add(Vec3 from, Vec3 to, int rgb, float width, int lifeTicks) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) BEAMS.add(new Beam(from, to, rgb & 0xFFFFFF, width, mc.level.getGameTime(), lifeTicks));
	}

	private static final RenderType HALO = RenderTypes.eyes(McuMod.id("textures/entity/glow.png"));
	private static final List<Beam> GLOWS = new ArrayList<>();

	/** A small burst of light. The vanilla flash fills half the screen from up close. */
	public static void glow(Vec3 at, int rgb, float size, int lifeTicks) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) GLOWS.add(new Beam(at, at, rgb & 0xFFFFFF, size, mc.level.getGameTime(), lifeTicks));
	}

	private static void glows(SubmitNodeCollector out, PoseStack pose, Vec3 camera, float now) {
		GLOWS.removeIf(g -> now >= g.start + g.life || now < g.start - 2);
		for (Beam g : GLOWS) {
			float fade = 1f - Math.max(0f, (now - g.start) / g.life);
			Vec3 at = g.from.subtract(camera);
			RuneDisc.submit(out, pose, HALO, at, at.scale(-1).normalize(), g.width, 0, argb(g.rgb, fade));
			RuneDisc.submit(out, pose, HALO, at.scale(0.99), at.scale(-1).normalize(), g.width * 0.45, 0, argb(0xFFFFFF, fade));
		}
	}

	/** Draws a beam for this frame only: things attached to a moving body. */
	public interface Pen {
		void beam(Vec3 from, Vec3 to, int rgb, float width);
	}

	/** Appears after a delay: sweeps, volleys. */
	public static void later(int delay, Vec3 from, Vec3 to, int rgb, float width, int lifeTicks) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) BEAMS.add(new Beam(from, to, rgb & 0xFFFFFF, width, mc.level.getGameTime() + delay, lifeTicks));
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null) return;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			float now = mc.level.getGameTime() + partial;
			Vec3 camera = context.levelState().cameraRenderState.pos;
			PoseStack pose = context.poseStack();
			glows(context.submitNodeCollector(), pose, camera, now);
			Pen pen = (from, to, rgb, width) -> context.submitNodeCollector().submitCustomGeometry(pose, GLOW, (p, vc) -> {
				ribbon(p, vc, from.subtract(camera), to.subtract(camera), width * 2.6f, argb(rgb, 0.45f));
				ribbon(p, vc, from.subtract(camera), to.subtract(camera), width, argb(0xFFFFFF, 0.9f));
			});
			ThrusterFx.draw(mc.level, BodyAnim.framePartial(), pen);
			WebFx.draw(mc.level, partial, pen);
			ArtilleryFx.draw(mc.level, partial, (from, to, rgb, width) -> context.submitNodeCollector().submitCustomGeometry(pose, PAINT, (p, vc) ->
					ribbon(p, vc, from.subtract(camera), to.subtract(camera), width, argb(rgb, 1f))));
			for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext(); ) {
				Beam beam = it.next();
				float age = (now - beam.start) / beam.life;
				if (now < beam.start && beam.start - now < 40) continue;
				if (age >= 1f || age < 0f) {
					it.remove();
					continue;
				}
				float fade = 1f - Math.max(0f, age);
				Vec3 a = beam.from.subtract(camera);
				Vec3 b = beam.to.subtract(camera);
				context.submitNodeCollector().submitCustomGeometry(pose, GLOW, (p, vc) -> {
					ribbon(p, vc, a, b, beam.width * 2.6f, argb(beam.rgb, 0.45f * fade));
					ribbon(p, vc, a, b, beam.width, argb(0xFFFFFF, fade));
				});
			}
		});
	}

	private static int argb(int rgb, float alpha) {
		return ((int) (255 * Math.clamp(alpha, 0f, 1f)) << 24) | rgb;
	}

	/** What comes out of a repulsor, for something that draws itself. */
	public static void jet(PoseStack pose, SubmitNodeCollector out, Vec3 from, Vec3 to, float width) {
		beam(pose, out, from, to, ThrusterFx.JET, width, 0.9f);
	}

	/** The same for something else that comes out of a body, and stays on it while that moves. @param strong 0 to 1 */
	public static void beam(PoseStack pose, SubmitNodeCollector out, Vec3 from, Vec3 to, int rgb, float width, float strong) {
		out.submitCustomGeometry(pose, GLOW, (p, vc) -> {
			ribbon(p, vc, from, to, width * 2.6f, argb(rgb, 0.5f * strong));
			ribbon(p, vc, from, to, width, argb(0xFFFFFF, strong));
		});
	}

	/** Two crossed quads along the segment: readable from any angle, including down the barrel. */
	private static void ribbon(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, float width, int argb) {
		Vec3 dir = b.subtract(a).normalize();
		Vec3 side = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(width / 2);
		Vec3 up = side.cross(dir).normalize().scale(width / 2);
		for (Vec3 off : new Vec3[]{side, up}) {
			quad(pose, vc, a, b, off, argb);
			quad(pose, vc, a, b, off.scale(-1), argb);
		}
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 off, int argb) {
		vertex(pose, vc, a.add(off), 0, 0, argb);
		vertex(pose, vc, b.add(off), 1, 0, argb);
		vertex(pose, vc, b.subtract(off), 1, 1, argb);
		vertex(pose, vc, a.subtract(off), 0, 1, argb);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 p, float u, float v, int argb) {
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
