package com.mcumod.client.render.multiverse;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.multiverse.SkyRift;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A jagged tear across the sky, leaning towards the ground: night inside, two cold lights along its lips, cracks running out of it. */
public class SkyRiftRenderer extends EntityRenderer<SkyRift, SkyRiftRenderer.State> {

	private static final RenderType GLOW = RenderTypes.eyes(McuMod.id("textures/entity/dormammu/plain.png")), NIGHT = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/dormammu/plain.png"));
	private static final int TEAL = 0x3FE0C8, ROSE = 0xF08CFF, DEEP = 0x0B0A24;
	private static final int PARTS = 18;
	private static final double LONG = 30, WIDE = 3.4, LEANS = Math.toRadians(40);

	public static class State extends EntityRenderState {
		float yaw, open;
		private float closes = -1;
	}

	public SkyRiftRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected boolean affectedByCulling(SkyRift one) {
		return false; // far longer than its box
	}

	@Override
	public void extractRenderState(SkyRift one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.yaw = one.getYRot();
		if (!one.isClosing()) state.closes = -1;
		else if (state.closes < 0) state.closes = state.ageInTicks;
		float shut = state.closes < 0 ? 0 : (state.ageInTicks - state.closes) / SkyRift.OPENS;
		state.open = Mth.clamp(state.ageInTicks / SkyRift.OPENS, 0f, 1f) * Mth.clamp(1 - shut, 0f, 1f);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		if (state.open > 0.01f) {
			double t = state.ageInTicks;
			lips(out, pose, state, NIGHT, 1, 0, RuneDisc.argb(DEEP, 0.95f));
			lips(out.order(1), pose, state, GLOW, 1.16, 0.86, RuneDisc.argb(TEAL, (float) (0.8 + 0.15 * Math.sin(t * 0.11))));
			lips(out.order(2), pose, state, GLOW, 1.5, 1.1, RuneDisc.argb(ROSE, (float) (0.35 + 0.12 * Math.sin(t * 0.07 + 1))));
			cracks(out.order(3), pose, state);
		}
		super.submit(state, pose, out, camera);
	}

	/** The same every time: where its edge goes in and out. */
	private static double jag(int i, int salt) {
		int h = (i * 374761393 + salt * 668265263) * 1274126177;
		return ((h ^ h >>> 15) & 255) / 255.0;
	}

	private static Vec3 at(State state, double along, double across) {
		Vec3 side = Vec3.directionFromRotation(0, state.yaw + 90), front = Vec3.directionFromRotation(0, state.yaw);
		return side.scale(along).add(front.scale(across * Math.cos(LEANS))).add(0, across * Math.sin(LEANS), 0);
	}

	/** Half its width there, without what its state makes of it. */
	private static double half(int i, int lip) {
		double x = i * 2.0 / PARTS - 1;
		return i == 0 || i == PARTS ? 0 : WIDE * (1 - x * x) * (0.45 + 0.75 * jag(i, lip));
	}

	private static double bend(int i) {
		return (jag(i, 7) - 0.5) * 2.2;
	}

	/** Both lips, between two shares of its width; from the middle when the second is none. */
	private static void lips(net.minecraft.client.renderer.OrderedSubmitNodeCollector out, PoseStack pose, State state, RenderType type, double outer, double inner, int argb) {
		out.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < PARTS; i++) for (int lip = -1; lip <= 1; lip += 2) {
				double x0 = (i * 2.0 / PARTS - 1) * LONG / 2 * state.open, x1 = ((i + 1) * 2.0 / PARTS - 1) * LONG / 2 * state.open;
				double w0 = half(i, lip) * lip * state.open, w1 = half(i + 1, lip) * lip * state.open;
				quad(p, vc, at(state, x0, bend(i) + w0 * inner), at(state, x1, bend(i + 1) + w1 * inner), at(state, x1, bend(i + 1) + w1 * outer), at(state, x0, bend(i) + w0 * outer), argb);
			}
		});
	}

	private static void cracks(net.minecraft.client.renderer.OrderedSubmitNodeCollector out, PoseStack pose, State state) {
		out.submitCustomGeometry(pose, GLOW, (p, vc) -> {
			for (int c = 0; c < 9; c++) {
				int i = 1 + c * 2, lip = c % 2 == 0 ? 1 : -1;
				double x = (i * 2.0 / PARTS - 1) * LONG / 2 * state.open, y = bend(i) + half(i, lip) * lip * state.open;
				float lit = (float) Math.max(0.15, Math.sin(state.ageInTicks * 0.16 + c * 1.9));
				for (int k = 0; k < 4; k++) {
					double nx = x + (jag(c * 5 + k, 11) - 0.5) * 2.4, ny = y + lip * (0.7 + jag(c * 5 + k, 13) * 1.5) * state.open, thin = 0.13 * (4 - k) / 4, next = 0.13 * (3 - k) / 4;
					quad(p, vc, at(state, x - thin, y), at(state, nx - next, ny), at(state, nx + next, ny), at(state, x + thin, y), RuneDisc.argb(TEAL, lit * state.open));
					x = nx;
					y = ny;
				}
			}
		});
	}

	/** From both sides. */
	private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int argb) {
		for (Vec3 v : new Vec3[]{a, b, c, d, d, c, b, a}) vc.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(argb).setUv(0.5f, 0.5f)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
