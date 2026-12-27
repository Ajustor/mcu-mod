package com.mcumod.client.render;

import com.mcumod.phases.story.entity.LokiDagger;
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

/** A dagger in flight: the item, point first, turning on itself. */
public class LokiDaggerRenderer extends EntityRenderer<LokiDagger, LokiDaggerRenderer.State> {

	private final ItemModelResolver itemModels;

	public LokiDaggerRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.itemModels = context.getItemModelResolver();
	}

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw, pitch;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(LokiDagger dagger, State state, float partialTick) {
		super.extractRenderState(dagger, state, partialTick);
		Vec3 way = dagger.getDeltaMovement();
		state.yaw = (float) Math.toDegrees(Math.atan2(way.x, way.z));
		state.pitch = (float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
		itemModels.updateForNonLiving(state.item, dagger.getItem(), ItemDisplayContext.NONE, dagger);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0f, state.boundingBoxHeight / 2f, 0f);
		pose.rotateDegrees(Axis.YP, state.yaw);
		pose.rotateDegrees(Axis.XP, 90f - state.pitch); // the blade of the model points up
		pose.rotateDegrees(Axis.YP, state.ageInTicks * 30f);
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
