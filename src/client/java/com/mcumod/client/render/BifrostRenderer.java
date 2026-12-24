package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.bifrost.BifrostColumn;
import com.mcumod.phases.phase3.bifrost.BifrostSequence;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Three sleeves of colours turning inside each other, white at heart, and the runes they burn into the ground. */
public class BifrostRenderer extends EntityRenderer<BifrostColumn, BifrostRenderer.State> {

	private static final RenderType BEAM = RenderTypes.eyes(McuMod.id("textures/entity/bifrost_beam.png"));
	private static final RenderType RUNES = RenderTypes.eyes(McuMod.id("textures/entity/bifrost_runes.png"));
	private static final RenderType BURN = RenderTypes.entityTranslucent(McuMod.id("textures/entity/bifrost_burn.png"));
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final int SIDES = 20;
	private static final float HEIGHT = 200;
	private static final double CIRCLE = 3.4;

	public BifrostRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		float age;
		float turn;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(BifrostColumn column) {
		return false;
	}

	@Override
	public void extractRenderState(BifrostColumn column, State state, float partialTick) {
		super.extractRenderState(column, state, partialTick);
		state.age = column.age(partialTick);
		state.turn = (float) Math.toRadians(column.getYRot());
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		float soot = BifrostSequence.soot(state.age), embers = BifrostSequence.embers(state.age), width = BifrostSequence.column(state.age);
		if (soot > 0) RuneDisc.submit(out, pose, BURN, new Vec3(0, 0.03, 0), UP, CIRCLE, state.turn, RuneDisc.argb(0xFFFFFF, soot));
		if (embers > 0.01f) RuneDisc.submit(out.order(1), pose, RUNES, new Vec3(0, 0.05, 0), UP, CIRCLE, state.turn, RuneDisc.argb(0xFFFFFF, embers * (0.85f + 0.15f * (float) Math.sin(state.age * 0.3))));
		if (width <= 0) return;
		// Circles that run down the column, one after the other.
		for (int i = 0; i < 4; i++) {
			float fall = 1 - (state.age * 0.09f + i / 4f) % 1f;
			RuneDisc.submit(out.order(1), pose, RUNES, new Vec3(0, fall * fall * 34, 0), UP, CIRCLE * (0.75 + 0.35 * fall), state.turn + state.age * 0.06, RuneDisc.argb(0xFFFFFF, width * (1 - fall) * 0.8f));
		}
		sleeve(out, pose, 2.9f * width, state.age * 0.045f, 0.055f, state.age, 0.55f * width);
		sleeve(out, pose, 2.1f * width, -state.age * 0.07f, 0.09f, state.age, 0.7f * width);
		sleeve(out, pose, 1.1f * width, state.age * 0.11f, 0.14f, state.age, 0.9f * width);
	}

	private static void sleeve(SubmitNodeCollector out, PoseStack pose, float radius, float turn, float speed, float age, float alpha) {
		int argb = RuneDisc.argb(0xFFFFFF, alpha);
		float scroll = age * speed;
		out.order(1).submitCustomGeometry(pose, BEAM, (p, vc) -> {
			for (int i = 0; i < SIDES; i++) {
				double a = i * 2 * Math.PI / SIDES + turn, b = (i + 1) * 2 * Math.PI / SIDES + turn;
				float x1 = (float) Math.cos(a) * radius, z1 = (float) Math.sin(a) * radius, x2 = (float) Math.cos(b) * radius, z2 = (float) Math.sin(b) * radius;
				float u1 = i / (float) SIDES, u2 = (i + 1) / (float) SIDES;
				wall(p, vc, x1, z1, u1, x2, z2, u2, scroll, argb);
				wall(p, vc, x2, z2, u2, x1, z1, u1, scroll, argb); // seen from inside too
			}
		});
	}

	private static void wall(PoseStack.Pose p, VertexConsumer vc, float x1, float z1, float u1, float x2, float z2, float u2, float scroll, int argb) {
		float top = scroll + HEIGHT / 26;
		vertex(p, vc, x1, -1, z1, u1, scroll, argb);
		vertex(p, vc, x2, -1, z2, u2, scroll, argb);
		vertex(p, vc, x2, HEIGHT, z2, u2, top, argb);
		vertex(p, vc, x1, HEIGHT, z1, u1, top, argb);
	}

	private static void vertex(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float v, int argb) {
		vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
	}
}
