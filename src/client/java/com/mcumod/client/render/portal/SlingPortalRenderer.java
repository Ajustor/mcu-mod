package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.core.portal.PortalFrame;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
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

/**
 * Ring of sparks around the view of the other side ({@link LivePortals}), or failing that a painted one
 * ({@link PortalView}). While the other side gets ready the ring is drawn little by little around nothing
 * ({@link PortalOpening}).
 */
public class SlingPortalRenderer extends EntityRenderer<SlingPortal, SlingPortalRenderer.State> {

	private static final Identifier SWIRL = McuMod.id("textures/entity/portal_swirl.png");
	private static final RenderType RING = RenderTypes.eyes(McuMod.id("textures/entity/portal_ring.png"));
	private static final int SEGMENTS = 40;
	private static final int AMBER = 0xFFB12E, PALE = 0xFFE3A0;

	public SlingPortalRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		PortalFrame frame;
		/** From the entity to the middle of the ring. */
		Vec3 center;
		Identifier view;
		float ring;
		float iris;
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
		state.center = state.frame.center().subtract(portal.position());
		state.portalId = portal.getId();
		state.view = PortalView.of(portal).orElse(null);
		PortalOpening opening = PortalOpening.of(portal);
		state.ring = opening.ring();
		state.iris = opening.iris();
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Vec3 center = state.center;
		Vec3 normal = state.frame.normal();
		double radius = SlingPortal.RADIUS * state.iris;
		boolean view = state.view != null;
		Identifier texture = view ? state.view : SWIRL;
		double spin = view ? 0 : state.ageInTicks * 0.05;
		Vec3 right = state.frame.right(), up = state.frame.up();
		RenderType live = LivePortals.surface(state.portalId);
		// From behind there is nothing but the ring: one only enters by the front.
		if (state.frame.side(camera.pos) <= 0 || state.iris <= 0) live = null;
		else if (live != null) {
			opening(collector, pose, live, center, right, up, normal, radius, depth(state.frame, camera.pos, state.iris < 1 ? 0 : radius));
		} else if (state.iris > 0) {
			// Glowing types write no depth: an ordinary disc underneath hides what is behind, such as the far end.
			disc(collector, pose, RenderTypes.entityCutout(texture), center, right, up, radius, state.iris, spin);
			disc(collector, pose, RenderTypes.eyes(texture), center.add(normal.scale(0.01)), right, up, radius, state.iris, spin);
		}
		float age = state.ageInTicks;
		// The texture leaves a margin around the ring for the sparks: its circle sits at 78 % of the half side.
		double size = SlingPortal.RADIUS / 0.78;
		for (int side = -1; side <= 1; side += 2) {
			Vec3 at = center.add(normal.scale(0.02 * side));
			Vec3 before = at.add(normal.scale(0.02 * side));
			if (state.ring < 1) {
				arc(collector.order(1), pose, at, right, up, size, state.ring, age * 0.35, RuneDisc.argb(AMBER, 1f));
				arc(collector.order(2), pose, before, right, up, size * 1.02, state.ring, -age * 0.22, RuneDisc.argb(PALE, 0.8f));
				RuneDisc.submit(collector.order(3), pose, RING, before.add(PortalOpening.head(right, up, state.ring).scale(SlingPortal.RADIUS)), normal,
						0.16 + 0.03 * Math.sin(age * 2.3), age * 1.3, RuneDisc.argb(PALE, 1f));
				continue;
			}
			RuneDisc.submit(collector.order(1), pose, RING, at, normal, size, age * 0.35, RuneDisc.argb(AMBER, 1f));
			RuneDisc.submit(collector.order(2), pose, RING, before, normal, size * (1.02 + 0.02 * Math.sin(age * 0.9)), -age * 0.22, RuneDisc.argb(PALE, 0.8f));
			// Sparks along the edge of what is opening.
			if (state.iris > 0 && state.iris < 1) {
				RuneDisc.submit(collector.order(3), pose, RING, before, normal, size * state.iris, age * 0.5, RuneDisc.argb(PALE, 1f - state.iris));
			}
		}
		super.submit(state, pose, collector, camera);
	}

	/** The part of the ring drawn so far, sparks included. */
	private static void arc(OrderedSubmitNodeCollector collector, PoseStack pose, Vec3 center, Vec3 right, Vec3 up, double size, double part, double spin, int argb) {
		int steps = Math.max(1, (int) Math.ceil(part * 72));
		collector.submitCustomGeometry(pose, RING, (p, vc) -> {
			for (int i = 0; i < steps; i++) {
				double a = PortalOpening.angle(part * i / steps), b = PortalOpening.angle(part * (i + 1) / steps);
				double[][] corners = {{a, 0.6}, {a, 1}, {b, 1}, {b, 0.6}};
				for (int k = 0; k < 8; k++) { // both sides: glowing render types are culled
					double[] c = corners[k < 4 ? k : 7 - k];
					Vec3 at = rim(center, right, up, c[0], size * c[1]);
					float u = (float) (0.5 + 0.5 * c[1] * Math.cos(c[0] + spin)), v = (float) (0.5 - 0.5 * c[1] * Math.sin(c[0] + spin));
					vc.addVertex(p, (float) at.x, (float) at.y, (float) at.z).setColor(argb).setUv(u, v)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
				}
			}
		});
	}

	/**
	 * Someone about to step through would have the disc cut by the near plane of their own eye. Its picture depends on
	 * the pixel only, not on the shape it is painted on: for them it becomes a shallow bowl, sunk behind the ring.
	 */
	private static double depth(PortalFrame frame, Vec3 eye, double radius) {
		if (frame.facesUp()) return 0; // the ground would show through the bowl; the eye never comes that near (PortalCrossing)
		double side = frame.side(eye);
		Vec3 across = eye.subtract(frame.center()).subtract(frame.normal().scale(side));
		return side < 1 && across.length() < radius * 0.97 ? 0.45 : 0;
	}

	private static void opening(SubmitNodeCollector collector, PoseStack pose, RenderType type, Vec3 center, Vec3 right, Vec3 up,
			Vec3 normal, double radius, double depth) {
		Vec3 bottom = center.subtract(normal.scale(depth));
		collector.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < SEGMENTS; i++) {
				double a = i * Math.PI * 2 / SEGMENTS, b = (i + 1) * Math.PI * 2 / SEGMENTS;
				for (Vec3 at : new Vec3[]{bottom, rim(bottom, right, up, a, radius), rim(bottom, right, up, b, radius), bottom}) {
					vc.addVertex(p, (float) at.x, (float) at.y, (float) at.z);
				}
				if (depth == 0) continue;
				for (Vec3 at : new Vec3[]{rim(center, right, up, a, radius), rim(center, right, up, b, radius), rim(bottom, right, up, b, radius), rim(bottom, right, up, a, radius)}) {
					vc.addVertex(p, (float) at.x, (float) at.y, (float) at.z);
				}
			}
		});
	}

	private static Vec3 rim(Vec3 center, Vec3 right, Vec3 up, double angle, double radius) {
		return center.add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
	}

	private static void disc(SubmitNodeCollector collector, PoseStack pose, RenderType type, Vec3 center, Vec3 right, Vec3 up,
			double radius, float open, double spin) {
		collector.submitCustomGeometry(pose, type, (p, vc) -> {
			for (int i = 0; i < SEGMENTS; i++) {
				double a = i * Math.PI * 2 / SEGMENTS, b = (i + 1) * Math.PI * 2 / SEGMENTS;
				vertex(p, vc, center, right, up, 0, 0, 0, spin);
				vertex(p, vc, center, right, up, a, radius, open, spin);
				vertex(p, vc, center, right, up, b, radius, open, spin);
				vertex(p, vc, center, right, up, 0, 0, 0, spin);
				vertex(p, vc, center, right, up, 0, 0, 0, spin);
				vertex(p, vc, center, right, up, b, radius, open, spin);
				vertex(p, vc, center, right, up, a, radius, open, spin);
				vertex(p, vc, center, right, up, 0, 0, 0, spin);
			}
		});
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vec3 center, Vec3 right, Vec3 up, double angle, double radius,
			double extent, double spin) {
		Vec3 p = center.add(right.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
		float u = (float) (0.5 + 0.49 * extent * Math.cos(angle + spin)), v = (float) (0.5 - 0.49 * extent * Math.sin(angle + spin));
		vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
