package com.mcumod.client.fx;

import com.mcumod.McuMod;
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
	private static final List<Beam> BEAMS = new ArrayList<>();

	private record Beam(Vec3 from, Vec3 to, int rgb, float width, long start, int life) {
	}

	private BeamRenderer() {
	}

	public static void add(Vec3 from, Vec3 to, int rgb, float width, int lifeTicks) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level != null) BEAMS.add(new Beam(from, to, rgb & 0xFFFFFF, width, mc.level.getGameTime(), lifeTicks));
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || BEAMS.isEmpty()) return;
			float now = mc.level.getGameTime() + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			Vec3 camera = context.levelState().cameraRenderState.pos;
			PoseStack pose = context.poseStack();
			for (Iterator<Beam> it = BEAMS.iterator(); it.hasNext(); ) {
				Beam beam = it.next();
				float age = (now - beam.start) / beam.life;
				if (age >= 1f || age < -1f) {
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
