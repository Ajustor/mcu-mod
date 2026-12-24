package com.mcumod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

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

	/** Square bar between two points, as thick as {@code from} and {@code to} say (half widths). */
	public static void beam(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, double from, double to, int argb, int light) {
		Vec3 along = b.subtract(a).normalize();
		Vec3 side = along.cross(Math.abs(along.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(along);
		Vec3[] near = new Vec3[4], far = new Vec3[4];
		for (int i = 0; i < 4; i++) {
			Vec3 corner = side.scale(i == 0 || i == 3 ? -1 : 1).add(up.scale(i < 2 ? -1 : 1));
			near[i] = a.add(corner.scale(from));
			far[i] = b.add(corner.scale(to));
		}
		for (int i = 0; i < 4; i++) {
			int j = (i + 1) % 4;
			face(pose, vc, near[i], near[j], far[j], far[i], a.lerp(b, 0.5), argb, light);
		}
		face(pose, vc, near[0], near[1], near[2], near[3], b, argb, light);
		face(pose, vc, far[0], far[1], far[2], far[3], a, argb, light);
	}

	/** Turned away from {@code inside}. */
	private static void face(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 inside, int argb, int light) {
		Vec3 n = b.subtract(a).cross(c.subtract(b)).normalize();
		if (n.dot(a.add(c).scale(0.5).subtract(inside)) < 0) {
			face(pose, vc, d, c, b, a, inside, argb, light);
			return;
		}
		face(pose, vc, (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, (float) c.x, (float) c.y, (float) c.z,
				(float) d.x, (float) d.y, (float) d.z, argb, light, (float) n.x, (float) n.y, (float) n.z);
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
