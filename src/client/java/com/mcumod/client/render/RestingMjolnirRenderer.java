package com.mcumod.client.render;

import com.mcumod.phases.phase1.entity.RestingMjolnir;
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

/** Mjolnir or Stormbreaker standing on its head, handle up. It trembles, no more, when the unworthy pull. */
public class RestingMjolnirRenderer extends EntityRenderer<RestingMjolnir, RestingMjolnirRenderer.State> {

	private final ItemModelResolver itemModels;

	public RestingMjolnirRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
		shadowRadius = 0.3f;
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw;
		float tremble;
		boolean axe;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(RestingMjolnir hammer, State state, float partialTick) {
		super.extractRenderState(hammer, state, partialTick);
		state.yaw = hammer.getYRot();
		state.tremble = hammer.tremble() == 0 ? 0f : (hammer.tremble() - partialTick) / RestingMjolnir.TREMBLE;
		state.axe = hammer.getItem().is(Phase3Items.STORMBREAKER);
		itemModels.updateForNonLiving(state.item, hammer.getItem(), ItemDisplayContext.NONE, hammer);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, -state.yaw);
		if (state.tremble > 0f) pose.rotateDegrees(Axis.ZP, (float) Math.sin(state.ageInTicks * 3.5f) * 3f * state.tremble);
		if (state.axe) pose.rotateDegrees(Axis.ZP, -14f); // its edge bites into the ground
		pose.translate(0f, 0.5f, 0f); // the model is centred on its block, head up
		pose.rotateDegrees(Axis.XP, 180f);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
