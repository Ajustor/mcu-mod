package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.mixin.RenderPipelinesInvoker;
import com.mcumod.client.mixin.RenderTypeInvoker;
import com.mcumod.phases.phase3.nidavellir.Nidavellir;
import com.mcumod.phases.phase3.nidavellir.NidavellirPlan;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * The dying star of Nidavellir: a glowing ball around its blocks. The game's fog would swallow the blocks alone, and they are
 * not loaded from the far side of the ring; light does not care about either.
 */
public final class StarRenderer {

	/** The game's plainest textured shader, the one without fog. */
	private static final RenderPipeline PIPELINE = RenderPipelinesInvoker.mcu$register(RenderPipeline.builder()
			.withLocation(McuMod.id("pipeline/star"))
			.withVertexShader("core/position_tex_color")
			.withFragmentShader("core/position_tex_color")
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.withCull(false)
			.build());
	private static final RenderType STAR = RenderTypeInvoker.mcu$create("mcu_star", RenderSetup.builder(PIPELINE)
			.withTexture("Sampler0", McuMod.id("textures/environment/dying_star.png")).createRenderSetup());

	private static final Vec3 CENTER = new Vec3(0.5, NidavellirPlan.STAR_Y + 0.5, 0.5);
	private static final double RADIUS = NidavellirPlan.STAR + 1.5;
	private static final int AROUND = 48, HIGH = 24;
	/** Ticks for a full turn. */
	private static final float TURN = 12000;

	private StarRenderer() {
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.level == null || !Nidavellir.isNidavellir(mc.level)) return;
			Vec3 center = CENTER.subtract(context.levelState().cameraRenderState.pos);
			float spin = (mc.level.getGameTime() % (long) TURN + mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)) / TURN * Mth.TWO_PI;
			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), STAR, (pose, vc) -> ball(pose, vc, center, spin));
		});
	}

	private static void ball(PoseStack.Pose pose, VertexConsumer vc, Vec3 center, float spin) {
		for (int i = 0; i < AROUND; i++) for (int j = 0; j < HIGH; j++) {
			vertex(pose, vc, center, spin, i, j);
			vertex(pose, vc, center, spin, i, j + 1);
			vertex(pose, vc, center, spin, i + 1, j + 1);
			vertex(pose, vc, center, spin, i + 1, j);
		}
	}

	/** Redder towards the edge, as every star is. */
	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 center, float spin, int i, int j) {
		float u = i / (float) AROUND, v = j / (float) HIGH;
		float yaw = u * Mth.TWO_PI + spin, pitch = v * Mth.PI;
		Vec3 out = new Vec3(Mth.sin(pitch) * Mth.cos(yaw), Mth.cos(pitch), Mth.sin(pitch) * Mth.sin(yaw));
		Vec3 at = center.add(out.scale(RADIUS));
		float facing = (float) Math.clamp(-out.dot(at.normalize()), 0.0, 1.0);
		int green = (int) (255 * Mth.lerp(facing, 0.5f, 1f)), blue = (int) (255 * Mth.lerp(facing, 0.22f, 1f));
		vc.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setUv(u, v).setColor(0xFF000000 | 255 << 16 | green << 8 | blue);
	}
}
