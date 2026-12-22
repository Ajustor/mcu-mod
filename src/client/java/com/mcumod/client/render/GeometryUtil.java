package com.mcumod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Tiny helpers to emit textured quads/boxes in entity vertex format (position, colour, uv, overlay, light, normal). */
public final class GeometryUtil {

	private GeometryUtil() {
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, int argb,
			float u, float v, int light, float nx, float ny, float nz) {
		vc.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(pose, nx, ny, nz);
	}

	/** Double-sided quad on the XY plane at depth {@code z} (full texture), facing -Z then +Z. */
	public static void quadXY(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float x1, float y1, float z,
			int argb, int light) {
		vertex(pose, vc, x0, y0, z, argb, 0, 0, light, 0, 0, -1);
		vertex(pose, vc, x0, y1, z, argb, 0, 1, light, 0, 0, -1);
		vertex(pose, vc, x1, y1, z, argb, 1, 1, light, 0, 0, -1);
		vertex(pose, vc, x1, y0, z, argb, 1, 0, light, 0, 0, -1);

		vertex(pose, vc, x1, y0, z, argb, 1, 0, light, 0, 0, 1);
		vertex(pose, vc, x1, y1, z, argb, 1, 1, light, 0, 0, 1);
		vertex(pose, vc, x0, y1, z, argb, 0, 1, light, 0, 0, 1);
		vertex(pose, vc, x0, y0, z, argb, 0, 0, light, 0, 0, 1);
	}

	/** Axis-aligned box, every face mapped to the full texture. Coordinates in blocks. */
	public static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
			int argb, int light) {
		// -Z / +Z
		face(pose, vc, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0, argb, light, 0, 0, -1);
		face(pose, vc, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1, argb, light, 0, 0, 1);
		// -X / +X
		face(pose, vc, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1, argb, light, -1, 0, 0);
		face(pose, vc, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0, argb, light, 1, 0, 0);
		// -Y / +Y
		face(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, argb, light, 0, -1, 0);
		face(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, argb, light, 0, 1, 0);
	}

	private static void face(PoseStack.Pose pose, VertexConsumer vc,
			float ax, float ay, float az, float bx, float by, float bz,
			float cx, float cy, float cz, float dx, float dy, float dz,
			int argb, int light, float nx, float ny, float nz) {
		vertex(pose, vc, ax, ay, az, argb, 0, 0, light, nx, ny, nz);
		vertex(pose, vc, bx, by, bz, argb, 1, 0, light, nx, ny, nz);
		vertex(pose, vc, cx, cy, cz, argb, 1, 1, light, nx, ny, nz);
		vertex(pose, vc, dx, dy, dz, argb, 0, 1, light, nx, ny, nz);
	}
}
