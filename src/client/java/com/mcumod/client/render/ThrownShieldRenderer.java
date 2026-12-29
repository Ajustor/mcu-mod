package com.mcumod.client.render;

import com.mcumod.phases.phase1.entity.ThrownShield;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** The shield in flight: the item's 3D model lying almost flat like a frisbee and spinning around its own axis. */
public class ThrownShieldRenderer extends EntityRenderer<ThrownShield, ThrownShieldRenderer.State> {

	private static final float SPIN_DEGREES_PER_TICK = 40f;
	/** 0 = flat; the rest tilts the painted face back towards the thrower. */
	private static final float TILT_DEGREES = 30f;

	private final ItemModelResolver itemModels;

	public ThrownShieldRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
		/** It leaves from the eyes of whoever throws it: until it is out of them, it would only fill their view, or their face. */
		boolean hidden;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThrownShield shield, State state, float partialTick) {
		super.extractRenderState(shield, state, partialTick);
		state.yaw = shield.getYRot(partialTick);
		state.hidden = !shield.isReturning() && shield.getOwner() != null && shield.getPosition(partialTick).distanceTo(shield.getOwner().getEyePosition(partialTick)) < 0.8;
		itemModels.updateForNonLiving(state.item, shield.getItem(), ItemDisplayContext.NONE, shield);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0f, state.boundingBoxHeight / 2f, 0f);
		pose.rotateDegrees(Axis.YP, state.yaw);
		pose.rotateDegrees(Axis.XP, -90f - TILT_DEGREES);
		pose.rotateDegrees(Axis.ZP, state.ageInTicks * SPIN_DEGREES_PER_TICK);
		if (!state.hidden) state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
