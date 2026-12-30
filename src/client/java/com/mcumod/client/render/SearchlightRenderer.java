package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.phases.story.world.SearchlightBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The lamp of the watchtower: it turns towards what it looks at, and its light goes all the way there, on the ground as well. */
public class SearchlightRenderer implements BlockEntityRenderer<SearchlightBlockEntity, SearchlightRenderer.State> {

	private static final RenderType BODY = RenderTypes.entityCutout(McuMod.id("textures/entity/searchlight.png")), LENS = RenderTypes.eyes(McuMod.id("textures/entity/searchlight.png"));
	private static final int WARM = 0xFFE9B8, SHINES = 14, EVERY = 4;
	private static final double NEAR = 72;

	public static class State extends BlockEntityRenderState {
		private float yaw, pitch;
		private boolean lit;
		private Vec3 end = Vec3.ZERO;
	}

	public SearchlightRenderer(BlockEntityRendererProvider.Context context) {
	}

	/** What its light does on the ground: moved a few times a second, and only for whoever can see it. */
	public static void shine(SearchlightBlockEntity lamp) {
		var player = Minecraft.getInstance().player;
		if (player == null || !lamp.isLit() || (lamp.getLevel().getGameTime() + lamp.getBlockPos().getX()) % EVERY != 0) return;
		Vec3 end = SearchlightBlockEntity.end(lamp.getLevel(), lamp.head(), pointed(lamp, 1));
		if (end.distanceTo(player.position()) > NEAR) return;
		DynamicLights.flash(end.add(0, 1, 0), SHINES, EVERY + 1);
		BeamRenderer.glow(end.add(0, 0.2, 0), WARM, 2.6f, EVERY + 3);
	}

	/** It takes a moment to turn to somebody, and to go back to its round. */
	private static Vec3 pointed(SearchlightBlockEntity lamp, float partial) {
		long now = System.nanoTime();
		Vec3 aim = lamp.aim(lamp.getLevel().getGameTime(), partial);
		if (lamp.shown == null || lamp.shown.distanceTo(aim) < 0.4 || now - lamp.shownAt > 1_000_000_000L) lamp.shown = aim;
		else lamp.shown = lamp.shown.lerp(aim, 1 - Math.exp(-(now - lamp.shownAt) / 1e9 * 3.5));
		lamp.shownAt = now;
		return lamp.shown;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SearchlightBlockEntity lamp, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
		BlockEntityRenderer.super.extractRenderState(lamp, state, partialTick, cameraPos, crumbling);
		Vec3 aim = pointed(lamp, partialTick), way = aim.subtract(lamp.head()).normalize();
		state.lit = lamp.isLit();
		state.yaw = (float) Math.toDegrees(Math.atan2(way.x, way.z));
		// Put out, it hangs its head.
		state.pitch = state.lit ? (float) -Math.toDegrees(Math.asin(way.y)) : 58;
		state.end = state.lit ? SearchlightBlockEntity.end(lamp.getLevel(), lamp.head(), aim).subtract(Vec3.atLowerCornerOf(lamp.getBlockPos())) : Vec3.ZERO;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0.5, 1.15, 0.5);
		pose.rotateDegrees(Axis.YP, state.yaw);
		int light = state.lightCoords;
		// Two arms hold it.
		out.submitCustomGeometry(pose, BODY, (p, vc) -> {
			for (int side = -1; side <= 1; side += 2) box(p, vc, side * 0.36f - 0.035f, -0.5f, -0.09f, side * 0.36f + 0.035f, 0.07f, 0.09f, 0, 16, 0, 16, light);
			box(p, vc, -0.39f, -0.5f, -0.09f, 0.39f, -0.44f, 0.09f, 0, 16, 0, 16, light);
		});
		pose.rotateDegrees(Axis.XP, state.pitch);
		out.submitCustomGeometry(pose, BODY, (p, vc) -> {
			box(p, vc, -0.3f, -0.3f, -0.28f, 0.3f, 0.3f, 0.34f, 16, 0, 32, 0, light);
			box(p, vc, -0.2f, -0.2f, -0.4f, 0.2f, 0.2f, -0.28f, 16, 0, 0, 0, light);
		});
		if (state.lit) out.submitCustomGeometry(pose, LENS, (p, vc) -> quad(p, vc, new float[][] {{-0.3f, 0.3f, 0.345f}, {-0.3f, -0.3f, 0.345f}, {0.3f, -0.3f, 0.345f}, {0.3f, 0.3f, 0.345f}}, 0, 0, 1, 48, 0, LightCoordsUtil.FULL_BRIGHT));
		pose.popPose();
		if (!state.lit) return;
		Vec3 head = new Vec3(0.5, 1.15, 0.5), way = state.end.subtract(head);
		float far = (float) way.length();
		BeamRenderer.cone(pose, out, head.add(way.scale(0.36 / far)), state.end, WARM, 0.55f, 0.55f + far * 0.17f, 0.34f);
		BeamRenderer.cone(pose, out, head.add(way.scale(0.36 / far)), head.add(way.scale(0.45)), WARM, 0.42f, 0.42f + far * 0.05f, 0.3f);
	}

	/** @param back where the back is on the picture, @param front where the front is; the sides are at 0, 0 */
	private static void box(PoseStack.Pose p, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int back, int backV, int front, int frontV, int light) {
		quad(p, vc, new float[][] {{x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}}, 0, 0, 1, front, frontV, light);
		quad(p, vc, new float[][] {{x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}, {x0, y1, z0}}, 0, 0, -1, back, backV, light);
		quad(p, vc, new float[][] {{x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}, {x1, y1, z0}}, 1, 0, 0, 0, 0, light);
		quad(p, vc, new float[][] {{x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}}, -1, 0, 0, 0, 0, light);
		quad(p, vc, new float[][] {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}}, 0, 1, 0, 0, 0, light);
		quad(p, vc, new float[][] {{x0, y0, z1}, {x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}}, 0, -1, 0, 0, 0, light);
	}

	/** A square of sixteen pixels of the picture, 64 by 32. */
	private static void quad(PoseStack.Pose p, VertexConsumer vc, float[][] at, float nx, float ny, float nz, int u, int v, int light) {
		for (int i = 0; i < 4; i++) vc.addVertex(p, at[i][0], at[i][1], at[i][2]).setColor(-1).setUv((u + (i > 1 ? 15.9f : 0.1f)) / 64, (v + (i == 1 || i == 2 ? 15.9f : 0.1f)) / 32)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}

	/** Its light goes further than its block. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return Mth.ceil(160);
	}
}
