package com.mcumod.client.render.station;

import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase2.entity.SuitFlight;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A suit on its way up or down, or one part of it, at the very instant of the frame. */
public class SuitFlightRenderer extends EntityRenderer<SuitFlight, SuitFlightRenderer.State> {

	private final EntityRenderDispatcher entities;
	/** Only to know where the palms and the soles are. */
	private final HumanoidModel<HumanoidRenderState> body;

	public SuitFlightRenderer(EntityRendererProvider.Context context) {
		super(context);
		entities = context.getEntityRenderDispatcher();
		body = new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE));
	}

	public static class State extends EntityRenderState {
		/** Null when something else is drawn in its place. */
		HumanoidRenderState suit;
		Frame frame;
		/** Null for a whole suit. */
		SuitPart part;
		float flicker;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(SuitFlight flight, float partialTick) {
		return super.getBoundingBoxForCulling(flight, partialTick).inflate(1.5);
	}

	@Override
	public void extractRenderState(SuitFlight flight, State state, float partialTick) {
		super.extractRenderState(flight, state, partialTick);
		state.suit = null;
		if (flight.isReplaced() || flight.isInStation()) return;
		Frame frame = state.frame = flight.draw(partialTick);
		state.x = frame.at().x;
		state.y = frame.at().y;
		state.z = frame.at().z;
		Set<SuitPart> parts = flight.parts();
		state.part = flight.plan().whole() || parts.isEmpty() ? null : parts.iterator().next();
		state.flicker = 0.9f + 0.2f * (float) Math.sin(state.ageInTicks * 2.3f);
		state.suit = StandingSuit.of(flight::piece, frame.yaw(), state.lightCoords);
		state.suit.xRot = flight.down(partialTick);
		if (state.part != null) return;
		state.suit.ageInTicks = flight.breath(partialTick);
		state.suit.walkAnimationPos = flight.stride();
		state.suit.walkAnimationSpeed = flight.stepping(partialTick);
		state.suit.yRot = flight.aside(partialTick);
		state.suit.setData(McuRenderData.SUIT_POSE, new SuitPose(frame, null));
	}

	/** That of the suit that stands there next, or stood there. */
	@Override
	protected float getShadowRadius(State state) {
		return state.suit == null || state.part != null ? 0f : 0.5f;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.suit == null) return;
		if (state.part != null) {
			StandingSuit.submitPart(state.suit, state.part, state.frame, (float) SuitSentry.TALL, 1, 0, entities, pose, collector, camera);
		} else {
			StandingSuit.submit(state.suit, entities, pose, collector, camera);
			if (state.frame.thrust() > 0.03f) jets(state, pose, collector);
		}
		super.submit(state, pose, collector, camera);
	}

	/** Out of the palms and the soles, wherever the pose has them. */
	private void jets(State state, PoseStack pose, SubmitNodeCollector collector) {
		SuitPose held = state.suit.getData(McuRenderData.SUIT_POSE);
		body.setupAnim(state.suit);
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, 180 - state.frame.yaw());
		held.lean(pose);
		pose.scale(-0.9375f, -0.9375f, 0.9375f);
		pose.translate(0f, -1.501f, 0f);
		float strong = state.frame.thrust() * state.flicker;
		jet(body.rightLeg, 0, 12.3f, 0.75f * strong, 0.14f, pose, collector);
		jet(body.leftLeg, 0, 12.3f, 0.75f * strong, 0.14f, pose, collector);
		jet(body.rightArm, -1, 10.4f, 0.5f * strong, 0.1f, pose, collector);
		jet(body.leftArm, 1, 10.4f, 0.5f * strong, 0.1f, pose, collector);
		pose.popPose();
	}

	private static void jet(ModelPart limb, float x, float tip, float length, float width, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		limb.translateAndRotate(pose);
		Vec3 from = new Vec3(x / 16, tip / 16, 0);
		BeamRenderer.jet(pose, collector, from, from.add(0, length, 0), width);
		pose.popPose();
	}
}
