package com.mcumod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** A glowing textured square facing any direction, spinning around its normal: mandalas, portal rims, shockwaves. */
public final class RuneDisc {

	private RuneDisc() {
	}

	/** @param center relative to the pose origin; @param size half side, in blocks; @param spin radians */
	public static void submit(OrderedSubmitNodeCollector collector, PoseStack pose, RenderType type, Vec3 center, Vec3 normal,
			double size, double spin, int argb) {
		Vec3 right = normal.cross(Math.abs(normal.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
		Vec3 up = right.cross(normal).normalize();
		Vec3 a = right.scale(Math.cos(spin)).add(up.scale(Math.sin(spin))).scale(size);
		Vec3 b = up.scale(Math.cos(spin)).subtract(right.scale(Math.sin(spin))).scale(size);
		collector.submitCustomGeometry(pose, type, (p, vc) -> {
			vertex(p, vc, center.subtract(a).add(b), 0, 0, argb);
			vertex(p, vc, center.subtract(a).subtract(b), 0, 1, argb);
			vertex(p, vc, center.add(a).subtract(b), 1, 1, argb);
			vertex(p, vc, center.add(a).add(b), 1, 0, argb);
			// Other side: glowing render types are culled.
			vertex(p, vc, center.add(a).add(b), 1, 0, argb);
			vertex(p, vc, center.add(a).subtract(b), 1, 1, argb);
			vertex(p, vc, center.subtract(a).subtract(b), 0, 1, argb);
			vertex(p, vc, center.subtract(a).add(b), 0, 0, argb);
		});
	}

	public static int argb(int rgb, float alpha) {
		return ((int) (255 * Math.clamp(alpha, 0f, 1f)) << 24) | (rgb & 0xFFFFFF);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 p, float u, float v, int argb) {
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(argb).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
