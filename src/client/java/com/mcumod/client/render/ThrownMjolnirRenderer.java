package com.mcumod.client.render;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.phases.phase1.entity.ThrownMjolnir;
import com.mcumod.phases.phase3.item.Phase3Items;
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
import net.minecraft.world.phys.Vec3;

/** The hammer in flight: head first on the way out, handle first on the way back to its master's hand. Spun first, it leaves a trail of light. */
public class ThrownMjolnirRenderer extends EntityRenderer<ThrownMjolnir, ThrownMjolnirRenderer.State> {

	private static final int TRAIL = 0xBFD8FF;
	/** Blocks behind it, spun as much as it can be. */
	private static final double LONGEST = 7;

	private final ItemModelResolver itemModels;

	public ThrownMjolnirRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
		float pitch;
		boolean returning;
		boolean axe;
		/** Up to where its trail goes from it, or null, and how bright it is. */
		Vec3 trail;
		float bright;
		/** It leaves from the eyes of whoever throws it: until it is out of them, it would only fill their view, or their face. */
		boolean hidden;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ThrownMjolnir hammer, State state, float partialTick) {
		super.extractRenderState(hammer, state, partialTick);
		state.yaw = hammer.getYRot(partialTick);
		state.pitch = hammer.getXRot(partialTick);
		state.returning = hammer.isReturning();
		state.axe = hammer.getItem().is(Phase3Items.STORMBREAKER);
		Vec3 speed = hammer.getDeltaMovement();
		state.bright = hammer.isReturning() ? 0f : hammer.spun();
		double gone = hammer.getOwner() == null ? Double.MAX_VALUE : hammer.getPosition(partialTick).distanceTo(hammer.getOwner().getEyePosition(partialTick));
		state.hidden = !hammer.isReturning() && gone < 0.8;
		state.trail = state.bright < 0.1f || speed.lengthSqr() < 0.01 ? null // never further back than whoever threw it
				: speed.normalize().scale(-Math.min(LONGEST * state.bright, Math.max(0, gone - 0.6)));
		itemModels.updateForNonLiving(state.item, hammer.getItem(), ItemDisplayContext.NONE, hammer);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.hidden) {
			super.submit(state, pose, collector, camera);
			return;
		}
		pose.pushPose();
		pose.translate(0f, state.boundingBoxHeight / 2f, 0f);
		pose.rotateDegrees(Axis.YP, state.yaw);
		if (state.axe) { // end over end, edge first
			pose.rotateDegrees(Axis.YP, 90f);
			pose.rotateDegrees(Axis.ZP, state.ageInTicks * (state.returning ? -48f : 48f));
		} else {
			pose.rotateDegrees(Axis.XP, (state.returning ? -90f : 90f) - state.pitch);
			if (!state.returning) pose.rotateDegrees(Axis.YP, state.ageInTicks * 35f);
		}
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		if (state.trail != null && state.trail.lengthSqr() > 0.01) {
			Vec3 at = new Vec3(0, state.boundingBoxHeight / 2, 0);
			for (int i = 1; i <= 3; i++) BeamRenderer.beam(pose, collector, at, at.add(state.trail.scale(i / 3.0)), TRAIL, 0.16f / i, 0.45f * state.bright); // thinner and fainter further back
		}
		super.submit(state, pose, collector, camera);
	}
}
