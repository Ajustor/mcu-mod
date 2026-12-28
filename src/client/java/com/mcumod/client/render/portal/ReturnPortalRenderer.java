package com.mcumod.client.render.portal;

import com.mcumod.McuMod;
import com.mcumod.client.render.RuneDisc;
import com.mcumod.phases.phase2.entity.ReturnPortal;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;

/** The ring of a sling portal, smaller, and two more inside it. Open in the middle: its owner has to see what comes. */
public class ReturnPortalRenderer extends EntityRenderer<ReturnPortal, ReturnPortalRenderer.State> {

	private static final RenderType RING = RenderTypes.eyes(McuMod.id("textures/entity/portal_ring.png"));
	private static final int AMBER = 0xFFB12E, PALE = 0xFFE3A0;

	public ReturnPortalRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		Vec3 normal = Vec3.ZERO;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ReturnPortal portal, State state, float partialTick) {
		super.extractRenderState(portal, state, partialTick);
		state.normal = Vec3.directionFromRotation(0, portal.getYRot());
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		float age = state.ageInTicks;
		double open = Math.clamp(Math.min(age / 6, (ReturnPortal.LIFE - age) / 6), 0.05, 1);
		// The circle of the ring sits at 78 % of its texture.
		double size = ReturnPortal.RADIUS / 0.78 * open;
		Vec3 middle = new Vec3(0, ReturnPortal.RADIUS, 0);
		RuneDisc.submit(collector, pose, RING, middle, state.normal, size * 0.62, -age * 0.3, RuneDisc.argb(AMBER, 0.7f));
		RuneDisc.submit(collector, pose, RING, middle.add(state.normal.scale(0.01)), state.normal, size * 0.32, age * 0.45, RuneDisc.argb(PALE, 0.5f));
		RuneDisc.submit(collector.order(1), pose, RING, middle.add(state.normal.scale(0.02)), state.normal, size, age * 0.35, RuneDisc.argb(AMBER, 1f));
		RuneDisc.submit(collector.order(2), pose, RING, middle.subtract(state.normal.scale(0.02)), state.normal, size * 1.02, -age * 0.22, RuneDisc.argb(PALE, 0.8f));
		super.submit(state, pose, collector, camera);
	}
}
