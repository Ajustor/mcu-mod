package com.mcumod.client.render.falcon;

import com.mcumod.phases.falcon.Redwing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** Redwing in the air: it leans into the circle it flies. */
public class RedwingRenderer extends EntityRenderer<Redwing, RedwingRenderer.State> {

	private final ModelPart body;

	public static class State extends EntityRenderState {
		float yaw, bank;
	}

	public RedwingRenderer(EntityRendererProvider.Context context) {
		super(context);
		body = context.bakeLayer(WingsLayer.layer("redwing", "body", false));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Redwing drone, State state, float partial) {
		super.extractRenderState(drone, state, partial);
		state.yaw = drone.getYRot(partial);
		state.bank = Mth.clamp(Mth.wrapDegrees(drone.getYRot() - drone.yRotO) * 5f, -40f, 40f);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0f, 0.15f + 0.03f * Mth.sin(state.ageInTicks * 0.2f), 0f);
		pose.rotateDegrees(Axis.YP, 180f - state.yaw);
		pose.rotateDegrees(Axis.ZP, 180f - state.bank); // models are upside down
		pose.scale(1.15f, 1.15f, 1.15f);
		collector.submitModelPart(body, pose, RenderTypes.entityCutout(WingsLayer.texture("redwing", "")), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
		collector.order(1).submitModelPart(body, pose, RenderTypes.entityTranslucentEmissive(WingsLayer.texture("redwing", "_emissive")), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
