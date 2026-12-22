package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Ring of sparks around the view of the other side ({@link PortalView}), or around a swirl when it cannot be seen. */
public class SlingPortalRenderer extends EntityRenderer<SlingPortal, SlingPortalRenderer.State> {

	private static final Identifier SWIRL = McuMod.id("textures/entity/portal_swirl.png");
	private static final RenderType RING = RenderTypes.eyes(McuMod.id("textures/entity/portal_ring.png"));
	private static final int SEGMENTS = 40;
	private static final float OPENING_TICKS = 9f;
	private static final int AMBER = 0xFFB12E;

	public SlingPortalRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		PortalFrame frame;
		Identifier view;
		float open;
		int portalId;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(SlingPortal portal, State state, float partialTick) {
		super.extractRenderState(portal, state, partialTick);
		state.frame = portal.frame();
		state.portalId = portal.getId();
		state.view = PortalView.of(portal).orElse(null);
		float t = Math.min(1f, state.ageInTicks / OPENING_TICKS);
		state.open = 1f - (1f - t) * (1f - t);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Vec3 center = new Vec3(0, SlingPortal.RADIUS, 0);
		Vec3 normal = state.frame.normal();
		double radius = SlingPortal.RADIUS * state.open;
		boolean view = state.view != null;
		Identifier texture = view ? state.view : SWIRL;
		double spin = view ? 0 : state.ageInTicks * 0.05;
		Vec3 right = normal.cross(new Vec3(0, 1, 0)).normalize();
		RenderType live = LivePortals.surface(state.portalId);
		// From behind there is nothing but the ring: one only enters by the front.
		if (state.frame.side(camera.pos) <= 0) live = null;
		else if (live != null) {
			opening(collector, pose, live, center, right, normal, radius, depth(state.frame, camera.pos, radius));
		} else {
			// Glowing types write no depth: an ordinary disc underneath hides what is behind, such as the far end.
			disc(collector, pose, RenderTypes.entityCutout(texture), center, right, radius, state.open, spin);
			disc(collector, pose, RenderTypes.eyes(texture), center.add(normal.scale(0.01)), right, radius, state.open, spin);
		}
		float age = state.ageInTicks;
		// The texture leaves a margin around the ring for the sparks: its circle sits at 78 % of the half side.
		double size = radius / 0.78;
		for (int side = -1; side <= 1; side += 2) {
			Vec3 at = center.add(normal.scale(0.02 * side));
			RuneDisc.submit(collector.order(1), pose, RING, at, normal, size, age * 0.35, RuneDisc.argb(AMBER, 1f));
			RuneDisc.submit(collector.order(2), pose, RING, at.add(normal.scale(0.02 * side)), normal, size * (1.02 + 0.02 * Math.sin(age * 0.9)), -age * 0.22, RuneDisc.argb(0xFFE3A0, 0.8f));
		}
		super.submit(state, pose, collector, camera);
	}

	/**
	 * Someone about to step through would have the disc cut by the near plane of their own eye. Its picture depends on
	 * the pixel only, not on the shape it is painted on: for them it becomes a shallow bowl, sunk behind the ring.
	 */
	private static double depth(PortalFrame frame, Vec3 eye, double radius) {
		double side = frame.side(eye);
		Vec3 across = eye.subtract(frame.center()).subtract(frame.normal().scale(side));
		return side < 1 && across.length() < radius * 0.97 ? 0.45 : 0;
	}

	private static void opening(SubmitNodeCollector collector, PoseStack pose, RenderType type, Vec3 center, Vec3 right,
			Vec3 normal, double radius, double depth) {
		Vec3 bottom = center.subtract(normal.scale(depth));
		collector.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < SEGMENTS; i++) {
				double a = i * Math.PI * 2 / SEGMENTS, b = (i + 1) * Math.PI * 2 / SEGMENTS;
				for (Vec3 at : new Vec3[]{bottom, rim(bottom, right, a, radius), rim(bottom, right, b, radius), bottom}) {
					vc.addVertex(p, (float) at.x, (float) at.y, (float) at.z);
				}
				if (depth == 0) continue;
				for (Vec3 at : new Vec3[]{rim(center, right, a, radius), rim(center, right, b, radius), rim(bottom, right, b, radius), rim(bottom, right, a, radius)}) {
					vc.addVertex(p, (float) at.x, (float) at.y, (float) at.z);
				}
			}
		});
	}

	private static Vec3 rim(Vec3 center, Vec3 right, double angle, double radius) {
		return center.add(right.scale(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
	}

	private static void disc(SubmitNodeCollector collector, PoseStack pose, RenderType type, Vec3 center, Vec3 right,
			double radius, float open, double spin) {
		collector.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < SEGMENTS; i++) {
				double a = i * Math.PI * 2 / SEGMENTS, b = (i + 1) * Math.PI * 2 / SEGMENTS;
				vertex(p, vc, center, right, 0, 0, 0, spin);
				vertex(p, vc, center, right, a, radius, open, spin);
				vertex(p, vc, center, right, b, radius, open, spin);
				vertex(p, vc, center, right, 0, 0, 0, spin);
				vertex(p, vc, center, right, 0, 0, 0, spin);
				vertex(p, vc, center, right, b, radius, open, spin);
				vertex(p, vc, center, right, a, radius, open, spin);
				vertex(p, vc, center, right, 0, 0, 0, spin);
			}
		});
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 center, Vec3 right, double angle, double radius,
			double extent, double spin) {
		Vec3 p = center.add(right.scale(Math.cos(angle) * radius)).add(0, Math.sin(angle) * radius, 0);
		float u = (float) (0.5 + 0.49 * extent * Math.cos(angle + spin)), v = (float) (0.5 - 0.49 * extent * Math.sin(angle + spin));
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
