package com.mcumod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Vector3f;

/**
 * What a piece comes through at its real size: only what is beyond is seen, up to the pixel. In the space of what is drawn, once placed.
 *
 * @param at      anywhere on it
 * @param towards the side that is seen, one long
 */
public record Slit(Vector3f at, Vector3f towards) {

	/** @param pose where these two are counted from */
	public static Slit of(PoseStack pose, float x, float y, float z, float towardsX, float towardsY, float towardsZ) {
		return new Slit(pose.last().pose().transformPosition(new Vector3f(x, y, z)), pose.last().pose().transformDirection(new Vector3f(towardsX, towardsY, towardsZ)).normalize());
	}

	/** Lets through what is beyond, cutting the faces that cross it. Faces of four corners. */
	VertexConsumer over(VertexConsumer out) {
		return new Cutter(this, out);
	}

	private static final class Cutter implements VertexConsumer {

		/** x, y, z, u, v. */
		private static final int SIZE = 5;

		private final Slit slit;
		private final VertexConsumer out;
		private final float[][] face = new float[4][], kept = new float[6][];
		private int count;

		private Cutter(Slit slit, VertexConsumer out) {
			this.slit = slit;
			this.out = out;
		}

		@Override
		public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
			face[count++] = new float[]{x, y, z, u, v};
			if (count < 4) return;
			count = 0;
			int n = 0;
			for (int i = 0; i < 4; i++) {
				float[] a = face[i], b = face[(i + 1) % 4];
				float da = beyond(a), db = beyond(b);
				if (da >= 0f) kept[n++] = a;
				if (da >= 0f == db >= 0f) continue;
				float[] between = new float[SIZE];
				for (int k = 0; k < SIZE; k++) between[k] = a[k] + (b[k] - a[k]) * da / (da - db);
				kept[n++] = between;
			}
			for (int i = 1; i + 1 < n; i += 2) {
				for (int corner : new int[]{0, i, i + 1, Math.min(i + 2, n - 1)}) {
					float[] p = kept[corner];
					out.addVertex(p[0], p[1], p[2], color, p[3], p[4], overlay, light, nx, ny, nz);
				}
			}
		}

		private float beyond(float[] p) {
			return (p[0] - slit.at.x) * slit.towards.x + (p[1] - slit.at.y) * slit.towards.y + (p[2] - slit.at.z) * slit.towards.z;
		}

		// Boxes only come through the one above.

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			throw new UnsupportedOperationException();
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			return this;
		}

		@Override
		public VertexConsumer setColor(int argb) {
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			return this;
		}
	}
}
