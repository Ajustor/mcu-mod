package com.mcumod.client.render;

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

/** The hammer in flight: head first on the way out, handle first on the way back to its master's hand. */
public class ThrownMjolnirRenderer extends EntityRenderer<ThrownMjolnir, ThrownMjolnirRenderer.State> {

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
		itemModels.updateForNonLiving(state.item, hammer.getItem(), ItemDisplayContext.NONE, hammer);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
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
		super.submit(state, pose, collector, camera);
	}
}
