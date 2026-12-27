package com.mcumod.client.render.invasion;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.phases.invasion.InvasionModule;
import com.mcumod.phases.invasion.SkyHole;
import com.mojang.blaze3d.pipeline.RenderTarget;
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
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Draws the hole in the sky (shader {@code core/sky_hole}). It is no thing with a surface: every pixel follows its own look
 * through the hole, into the storm and to the stars behind, so that it has a depth from wherever one stands. It is drawn for the
 * whole level, whatever is loaded, and written into the depth of the picture: what comes out of it does come out of it.
 */
public final class SkyHoleView {

	private static final Identifier SMOKE = McuMod.id("textures/environment/sky_smoke.png");
	private static final RenderPipeline HOLE = pipeline("hole").withColorTargetState(ColorTargetState.DEFAULT).withDepthStencilState(DepthStencilState.DEFAULT).build(),
			CLOUD = pipeline("cloud").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false)).build(),
			BEAM = pipeline("beam").withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false)).build();
	private static final int INDICES = 36;
	/** Boxes are drawn no farther than that, at the same place in the picture. */
	private static final double NEARER = 60;
	/** Ticks of a possible flash of lightning. */
	private static final int FLASH = 17;

	private static GpuBuffer cube;

	private SkyHoleView() {
	}

	private static RenderPipeline.Builder pipeline(String part) {
		return RenderPipeline.builder()
				.withLocation(McuMod.id("pipeline/sky_" + part))
				.withVertexShader(McuMod.id("core/sky_hole"))
				.withFragmentShader(McuMod.id("core/sky_hole"))
				.withShaderDefine(part.toUpperCase(java.util.Locale.ROOT))
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				.withVertexBinding(0, DefaultVertexFormat.POSITION)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withCull(true); // only the far walls of the box: there is one of them for every pixel, inside or outside
	}

	public static void register() {
		for (RenderPipeline one : List.of(HOLE, CLOUD, BEAM)) RenderPipelinesInvoker.mcu$register(one);
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> prepare());
		LevelRenderEvents.END_MAIN.register(context -> around(context.levelState()));
	}

	private static SkyHole hole(Minecraft mc) {
		return mc.level == null || LivePortals.isDrawing() ? null : mc.level.getAttached(InvasionModule.SKY_HOLE);
	}

	/** Nothing can be sent to the graphics card once a pass has begun. */
	private static void prepare() {
		Minecraft mc = Minecraft.getInstance();
		if (hole(mc) == null) return;
		if (cube == null) cube = build();
		mc.getTextureManager().getTexture(SMOKE);
		RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(INDICES);
	}

	/** As solid as the ground, and drawn right after it: all that is transparent may still be in front. Within the pass of the ground. */
	public static void seenThrough(RenderPass pass, LevelRenderState state) {
		Minecraft mc = Minecraft.getInstance();
		SkyHole hole = hole(mc);
		if (hole == null || cube == null) return;
		Frame frame = new Frame(mc, hole, state);
		if (frame.radius < 0.3f) return;
		draw(pass, HOLE, frame.uniforms(frame.centre, new Vec3(frame.radius * 1.1 + 0.1, 0.5, frame.radius * 1.1 + 0.1)));
	}

	/** The storm and the beam, over everything else. */
	private static void around(LevelRenderState state) {
		Minecraft mc = Minecraft.getInstance();
		SkyHole hole = hole(mc);
		if (hole == null || cube == null) return;
		Frame frame = new Frame(mc, hole, state);
		if (hole.phase() == SkyHole.Phase.CLOSING && frame.now - hole.since() > SkyHole.CLOSES) return;
		float wide = frame.radius + frame.size * 1.55f;
		GpuBufferSlice cloud = frame.uniforms(frame.centre.add(0, frame.size * 0.06, 0), new Vec3(wide, frame.size * 0.47, wide)),
				beam = frame.uniforms(frame.centre.subtract(0, frame.height / 2, 0), new Vec3(26, frame.height / 2 + 26, 26));
		RenderTarget screen = mc.gameRenderer.mainRenderTarget();
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "MCU hole in the sky", screen.getColorTextureView(), Optional.empty(),
				screen.getDepthTextureView(), OptionalDouble.empty())) {
			draw(pass, CLOUD, cloud);
			draw(pass, BEAM, beam);
		}
	}

	private static void draw(RenderPass pass, RenderPipeline pipeline, GpuBufferSlice uniforms) {
		RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
		pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("DynamicTransforms", uniforms);
		pass.setUniform("Sampler0", Minecraft.getInstance().getTextureManager().getTexture(SMOKE).getTextureView(), RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR));
		pass.setVertexBuffer(0, cube.slice());
		pass.setIndexBuffer(quads.getBuffer(INDICES), quads.type());
		pass.drawIndexed(INDICES, 1, 0, 0, 0);
	}

	/** What the shader is told, the same for its three parts. */
	private static final class Frame {
		final double now, height;
		final Vec3 centre;
		final float radius, size;
		private final Matrix4f view;
		private final Vector4f light, shape, beam;

		Frame(Minecraft mc, SkyHole hole, LevelRenderState state) {
			now = mc.level.getGameTime() + (double) mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
			float storm = hole.storm(now);
			centre = hole.centre().subtract(state.cameraRenderState.pos);
			height = hole.plane() - hole.device().getY() - 0.8;
			radius = (float) SkyHole.RADIUS * hole.width(now);
			size = (float) SkyHole.RADIUS * (0.45f + 0.55f * storm);
			view = new Matrix4f(state.cameraRenderState.viewRotationMatrix);
			light = new Vector4f(brightness(state.cloudColor), flash(now) * storm, strikes(now), RenderSystem.getDevice().getDeviceInfo().isZZeroToOne() ? 1 : 0);
			shape = new Vector4f(radius, (float) (now % 72000) / 20f, size, Mth.clamp(storm * 1.4f, 0f, 1f));
			beam = new Vector4f(hole.beam(now), hole.cut(now), power(hole, now), burst(hole, now));
		}

		/** @param box its middle, from the eye */
		GpuBufferSlice uniforms(Vec3 box, Vec3 half) {
			double far = new Vec3(Math.abs(box.x) + half.x, Math.abs(box.y) + half.y, Math.abs(box.z) + half.z).length();
			Matrix4f more = new Matrix4f().setColumn(0, shape)
					.setColumn(1, new Vector4f((float) box.x, (float) box.y, (float) box.z, (float) Math.min(1, NEARER / far)))
					.setColumn(2, new Vector4f((float) half.x, (float) half.y, (float) half.z, (float) height))
					.setColumn(3, beam);
			return RenderSystem.getDynamicUniforms().writeTransform(view, light, new Vector3f((float) centre.x, (float) centre.y, (float) centre.z), more);
		}
	}

	/** Day, dusk, rain and night, as the game's own clouds have it. */
	private static float brightness(int clouds) {
		float seen = ((clouds >> 16 & 255) * 0.3f + (clouds >> 8 & 255) * 0.59f + (clouds & 255) * 0.11f) / 255f;
		return Mth.clamp((seen - 0.1f) / 0.85f, 0f, 1f);
	}

	private static float power(SkyHole hole, double now) {
		float t = (float) (now - hole.since());
		return switch (hole.phase()) {
			case CHARGING -> Mth.clamp(t / SkyHole.CHARGES, 0f, 1f) * (0.7f + 0.3f * Mth.sin(t * 0.9f));
			default -> 1f;
		};
	}

	/** The light where the beam meets the sky: when it strikes, and when the hole shuts on itself. */
	private static float burst(SkyHole hole, double now) {
		float t = (float) (now - hole.since());
		return switch (hole.phase()) {
			case CHARGING -> 0f;
			case RISING -> Mth.clamp((t - SkyHole.RISES + 14) / 8, 0f, 1f) * 2.2f;
			case OPENING -> 0.35f + 1.85f * Mth.clamp(1 - t / 46, 0f, 1f);
			case OPEN -> 0.35f;
			case CLOSING -> hole.from() <= 0 ? 0f : Mth.clamp((t - SkyHole.CLOSES + 34) / 18, 0f, 1f) * Mth.clamp((SkyHole.CLOSES - t) / 14, 0f, 1f) * 3.4f + 0.35f * Mth.clamp(1 - t / 30, 0f, 1f);
		};
	}

	private static long lightning(double now) {
		long mixed = (long) Math.floor(now / FLASH) * 0x9E3779B97F4A7C15L;
		mixed = (mixed ^ mixed >>> 29) * 0xBF58476D1CE4E5B9L;
		return mixed ^ mixed >>> 32;
	}

	private static float flash(double now) {
		if ((lightning(now) & 7) > 2) return 0f;
		float t = (float) (now - Math.floor(now / FLASH) * FLASH);
		return t < 2 ? 1f : t < 4 ? 0.25f : t < 6 ? 0.85f : Math.max(0f, 0.6f - (t - 6) * 0.08f);
	}

	/** Where, in radians. */
	private static float strikes(double now) {
		return (lightning(now) >>> 8 & 1023) / 1023f * Mth.TWO_PI;
	}

	/** Its faces are seen from inside. */
	private static GpuBuffer build() {
		try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION.getVertexSize())) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION);
			for (int axis = 0; axis < 3; axis++) for (int side = -1; side <= 1; side += 2) for (int corner = 0; corner < 4; corner++) {
				int turn = side < 0 ? corner : 3 - corner;
				float a = turn == 0 || turn == 3 ? -1 : 1, b = turn < 2 ? -1 : 1;
				if (axis == 0) builder.addVertex(side, a, b);
				else if (axis == 1) builder.addVertex(b, side, a);
				else builder.addVertex(a, b, side);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				return RenderSystem.getDevice().createBuffer(() -> "MCU hole in the sky", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
			}
		}
	}
}
