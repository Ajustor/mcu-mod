package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.entity.ScoutDrone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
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

/** The scout of Spider-Man's suit: a body the size of a hand under four rotors, never quite still. */
public class ScoutDroneRenderer extends EntityRenderer<ScoutDrone, ScoutDroneRenderer.State> {

	private static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("scout_drone"), "main");
	private static final float SIZE = 1.1f;

	private final ModelPart body;

	public static class State extends EntityRenderState {
		float yaw;
	}

	public ScoutDroneRenderer(EntityRendererProvider.Context context) {
		super(context);
		body = context.bakeLayer(LAYER);
	}

	public static void register() {
		ModelLayerRegistry.registerModelLayer(LAYER, () -> SuitModelLoader.loadLimb("scout_drone", "body", false));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(ScoutDrone drone, State state, float partial) {
		super.extractRenderState(drone, state, partial);
		state.yaw = drone.getYRot(partial);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0f, 0.12f + 0.04f * Mth.sin(state.ageInTicks * 0.2f), 0f);
		pose.rotateDegrees(Axis.YP, -state.yaw);
		pose.rotateDegrees(Axis.ZP, 180f + 5f * Mth.sin(state.ageInTicks * 0.13f)); // models are upside down
		pose.scale(SIZE, SIZE, SIZE);
		collector.submitModelPart(body, pose, RenderTypes.entityCutout(SuitLimbsLayer.texture("scout_drone", "")), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
		collector.order(1).submitModelPart(body, pose, RenderTypes.entityTranslucentEmissive(SuitLimbsLayer.texture("scout_drone", "_emissive")),
				LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, -1);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
