package com.mcumod.client.render.octopus;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** The harness and its four arms on the back of whoever wears them. */
public class ArmsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

	public ArmsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		ArmsFrame frame = state.getData(ArmsView.ARMS);
		if (frame == null || state.isInvisible) return;
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		pose.scale(1 / 16f, 1 / 16f, 1 / 16f);
		ArmsMesh.get().submit(frame, pose, collector, light, LivingEntityRenderer.getOverlayCoords(state, 0f));
		pose.popPose();
	}
}
