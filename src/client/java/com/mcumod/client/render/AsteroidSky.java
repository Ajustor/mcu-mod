package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.phases.phase3.knowhere.KnowherePlan;
import com.mcumod.phases.phase3.space.AsteroidPlan;
import com.mcumod.phases.phase3.space.Orbit;
import com.mcumod.phases.phase3.space.Planet;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The asteroids that are too far to be there, drawn in the sky from the same plan as their blocks: a rough shape each, which
 * the real one covers once it is loaded. Nothing pops up when one gets near.
 */
public final class AsteroidSky {

	private static final RenderPipeline PIPELINE = RenderPipeline.builder()
			.withLocation(McuMod.id("pipeline/asteroids"))
			.withVertexShader(Identifier.withDefaultNamespace("core/position_color"))
			.withFragmentShader(Identifier.withDefaultNamespace("core/position_color"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withCull(true).build();
	private static final int AROUND = 14, UP = 9, QUADS = AROUND * UP;
	/** The head of Knowhere, for its face to be known from afar. */
	private static final int HEAD_AROUND = 128, HEAD_UP = 80, MOST = HEAD_AROUND * HEAD_UP;
	private static final double HEAD = 95;
	/** Everything is drawn this much smaller and nearer: the picture is the same, and nothing is beyond what the game draws. */
	private static final float SCALE = 0.05f;
	/** Smaller than that on the screen, there is no need. */
	private static final double SPECK = 0.0035;
	private static final double SUN_X = 0.4851, SUN_Y = 0.7276, SUN_Z = 0.4851;

	private record Shape(double x, double y, double z, double radius, int first, int quads) {
	}

	private record Built(List<Shape> shapes, float[] places, int[] colours) {
	}

	private static CompletableFuture<Built> work;
	private static List<Shape> shapes;
	private static GpuBuffer mesh;
	private static Vec3 eye;
	private static final List<Shape> seen = new ArrayList<>();

	private AsteroidSky() {
	}

	public static void register() {
		RenderPipelinesInvoker.mcu$register(PIPELINE);
	}

	/** How many are in the picture (test scenes). */
	public static int count() {
		return seen.size();
	}

	/** Before the pass of the sky begins. */
	public static void prepare(Vec3 fromEarth) {
		seen.clear();
		if (shapes == null) {
			if (work == null) work = CompletableFuture.supplyAsync(AsteroidSky::build, Util.backgroundExecutor());
			if (!work.isDone()) return;
			Built built = work.join();
			mesh = upload(built);
			shapes = built.shapes;
			work = null;
		}
		eye = fromEarth.add(0, Orbit.MIDDLE_Y, 0);
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(MOST * 6);
		for (Shape one : shapes) {
			double far = away(one);
			// One is inside, or next to it: it is there for real.
			if (far > one.radius + 24 && one.radius / far > SPECK && !hidden(one, far)) seen.add(one);
		}
		seen.sort((a, b) -> Double.compare(away(b), away(a)));
	}

	private static double away(Shape one) {
		return Math.sqrt(eye.distanceToSqr(one.x, one.y, one.z));
	}

	/** Behind a planet. */
	private static boolean hidden(Shape one, double far) {
		Vec3 way = new Vec3(one.x, one.y, one.z).subtract(eye).scale(1 / far);
		for (Planet planet : Planet.values()) {
			if (!planet.hasAir()) continue;
			Orbit.Point from = planet.from(eye.x, eye.y, eye.z);
			double along = -(from.x() * way.x + from.y() * way.y + from.z() * way.z);
			if (along <= 0 || along > far) continue;
			double off = from.x() * from.x() + from.y() * from.y() + from.z() * from.z() - along * along;
			if (off < Orbit.RADIUS * Orbit.RADIUS) return true;
		}
		return false;
	}

	/** Within the pass of the sky, over the stars and the planets. The farthest first; they leave no trace in the depth. */
	public static void render(RenderPass pass) {
		if (seen.isEmpty() || mesh == null) return;
		Matrix4f view = RenderSystem.getModelViewMatrixCopy().scale(SCALE).translate((float) -eye.x, (float) -eye.y, (float) -eye.z);
		GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().writeTransform(view, new Vector4f(1, 1, 1, 1 - SpaceView.jumping()), new Vector3f(), new Matrix4f());
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", uniforms);
		pass.setVertexBuffer(0, mesh.slice());
		pass.setIndexBuffer(quads.getBuffer(MOST * 6), quads.type());
		for (Shape one : seen) pass.drawIndexed(one.quads * 6, 1, 0, one.first, 0);
	}

	private static Built build() {
		double far = AsteroidPlan.END + 200, star = 700;
		List<AsteroidPlan.Rock> rocks = new ArrayList<>(AsteroidPlan.rocks(AsteroidPlan.FIELD_X - far, AsteroidPlan.FIELD_Z - far, AsteroidPlan.FIELD_X + far, AsteroidPlan.FIELD_Z + far));
		for (AsteroidPlan.Rock rock : AsteroidPlan.rocks(Planet.NIDAVELLIR.x - star, Planet.NIDAVELLIR.z - star, Planet.NIDAVELLIR.x + star, Planet.NIDAVELLIR.z + star)) {
			if (rock.boulder() != null && !rocks.contains(rock)) rocks.add(rock);
		}
		List<Shape> shapes = new ArrayList<>();
		float[] places = new float[(rocks.size() * QUADS + MOST) * 12];
		int[] colours = new int[rocks.size() * QUADS + MOST];
		int vertex = 0;
		for (AsteroidPlan.Rock rock : rocks) {
			shapes.add(new Shape(rock.x(), rock.y(), rock.z(), rock.radius(), vertex, QUADS));
			double[][][] skin = new double[AROUND + 1][UP + 1][];
			AsteroidPlan.Mat[][] mats = new AsteroidPlan.Mat[AROUND + 1][UP + 1];
			for (int i = 0; i <= AROUND; i++) for (int j = 0; j <= UP; j++) {
				if (i == AROUND) {
					skin[i][j] = skin[0][j];
					mats[i][j] = mats[0][j];
					continue;
				}
				double turn = i * 2 * Math.PI / AROUND, up = Math.PI * j / UP - Math.PI / 2;
				double wx = Math.cos(turn) * Math.cos(up), wy = Math.sin(up), wz = Math.sin(turn) * Math.cos(up), out = rock.surface(wx, wy, wz);
				skin[i][j] = new double[]{rock.x() + wx * out, rock.y() + wy * out, rock.z() + wz * out};
				mats[i][j] = rock.at((int) Math.floor(skin[i][j][0]), (int) Math.floor(skin[i][j][1]), (int) Math.floor(skin[i][j][2]));
			}
			for (int i = 0; i < AROUND; i++) for (int j = 0; j < UP; j++) {
				double[][] quad = {skin[i][j], skin[i][j + 1], skin[i + 1][j + 1], skin[i + 1][j]}; // seen from outside, the right way round
				for (int k = 0; k < 4; k++) for (int c = 0; c < 3; c++) places[(vertex + k) * 3 + c] = (float) quad[k][c];
				colours[vertex / 4] = colour(new AsteroidPlan.Mat[]{mats[i][j], mats[i][j + 1], mats[i + 1][j + 1], mats[i + 1][j]}, light(quad));
				vertex += 4;
			}
		}
		head(shapes, places, colours, vertex);
		return new Built(shapes, places, colours);
	}

	/** A little smaller than it is, so that its blocks cover it once one is near enough to see them. */
	private static void head(List<Shape> shapes, float[] places, int[] colours, int vertex) {
		Planet at = Planet.KNOWHERE;
		shapes.add(new Shape(at.x, at.y, at.z, HEAD, vertex, MOST));
		double[][][] skin = new double[HEAD_AROUND + 1][HEAD_UP + 1][];
		for (int i = 0; i <= HEAD_AROUND; i++) for (int j = 0; j <= HEAD_UP; j++) {
			double turn = i % HEAD_AROUND * 2 * Math.PI / HEAD_AROUND, up = Math.PI * j / HEAD_UP - Math.PI / 2;
			double wx = Math.cos(turn) * Math.cos(up), wy = Math.sin(up), wz = Math.sin(turn) * Math.cos(up), out = KnowherePlan.surface(wx, wy, wz) - 1.5;
			skin[i][j] = new double[]{wx * out, wy * out, wz * out};
		}
		for (int i = 0; i < HEAD_AROUND; i++) for (int j = 0; j < HEAD_UP; j++) {
			double[][] quad = {skin[i][j], skin[i][j + 1], skin[i + 1][j + 1], skin[i + 1][j]};
			double x = 0, y = 0, z = 0;
			for (int k = 0; k < 4; k++) {
				x += quad[k][0] / 4;
				y += quad[k][1] / 4;
				z += quad[k][2] / 4;
				for (int c = 0; c < 3; c++) places[(vertex + k) * 3 + c] = (float) (quad[k][c] + (c == 0 ? at.x : c == 1 ? at.y : at.z));
			}
			// Where the eyes are, the lights of the city, at the bottom of them.
			boolean eye = KnowherePlan.isEye(x, y + KnowherePlan.MIDDLE, z);
			double deep = Math.clamp((92 - Math.sqrt(x * x + y * y + z * z)) / 46, 0, 1);
			int base = eye ? 0xF0A858 : KnowherePlan.shell((int) Math.floor(x), (int) Math.floor(y + KnowherePlan.MIDDLE), (int) Math.floor(z)) == KnowherePlan.Mat.WORN ? 0x6B5D55 : 0x8F8071;
			double lit = eye ? 0.08 + 0.5 * deep * deep : 0.5 + 0.5 * Math.max(light(quad), -0.5);
			colours[vertex / 4] = 0xFF000000 | (int) ((base >> 16) * lit) << 16 | (int) ((base >> 8 & 255) * lit) << 8 | (int) ((base & 255) * lit);
			vertex += 4;
		}
	}

	private static double light(double[][] quad) {
		double ax = quad[2][0] - quad[0][0], ay = quad[2][1] - quad[0][1], az = quad[2][2] - quad[0][2];
		double bx = quad[3][0] - quad[1][0], by = quad[3][1] - quad[1][1], bz = quad[3][2] - quad[1][2];
		double x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx, long_ = Math.sqrt(x * x + y * y + z * z);
		return long_ < 1e-9 ? 0 : (x * SUN_X + y * SUN_Y + z * SUN_Z) / long_;
	}

	/** That of the four corners together: from far away nobody sees patches with straight edges. */
	private static int colour(AsteroidPlan.Mat[] corners, double sun) {
		double lit = 0.50 + 0.36 * Math.max(sun, -0.35), r = 0, g = 0, b = 0;
		for (AsteroidPlan.Mat mat : corners) {
			int base = switch (mat) {
				case ICE -> 0x8FB4E8;
				case PALLADIUM -> 0x8A8078;
				case VIBRANIUM -> 0x8F9CFF;
				case CRUST -> 0x6E6157;
				case DEEPSLATE, URU -> 0x55555A;
				default -> 0x4F4E52;
			};
			double k = (mat == AsteroidPlan.Mat.VIBRANIUM ? 1 : lit) / 4;
			r += (base >> 16) * k;
			g += (base >> 8 & 255) * k;
			b += (base & 255) * k;
		}
		return 0xFF000000 | (int) Math.min(255, r) << 16 | (int) Math.min(255, g) << 8 | (int) Math.min(255, b);
	}

	private static GpuBuffer upload(Built built) {
		int vertices = built.places.length / 3;
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(vertices * DefaultVertexFormat.POSITION_COLOR.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
			for (int i = 0; i < vertices; i++) builder.addVertex(built.places[i * 3], built.places[i * 3 + 1], built.places[i * 3 + 2]).setColor(built.colours[i / 4]);
			try (MeshData data = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "MCU asteroids", GpuBuffer.USAGE_VERTEX, data.vertexBuffer());
			}
		}
	}
}
