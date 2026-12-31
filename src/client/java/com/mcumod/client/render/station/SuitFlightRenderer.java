package com.mcumod.client.render.station;

import com.mcumod.client.render.McuRenderData;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase2.entity.SuitFlight;
import com.mcumod.phases.phase2.entity.SuitSentry;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** A suit on its way up or down, or one part of it, at the very instant of the frame. */
public class SuitFlightRenderer extends EntityRenderer<SuitFlight, SuitFlightRenderer.State> {

	private final EntityRenderDispatcher entities;
	private final SuitJets jets;

	public SuitFlightRenderer(EntityRendererProvider.Context context) {
		super(context);
		entities = context.getEntityRenderDispatcher();
		jets = new SuitJets(context);
	}

	public static class State extends EntityRenderState {
		/** Null when something else is drawn in its place. */
		HumanoidRenderState suit;
		Frame frame;
		/** Null for a whole suit. */
		SuitPart part;
		float flicker, tall;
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
		if (flight.isReplaced() || flight.isInStation() || flight.isStillOn()) return;
		Frame frame = state.frame = flight.draw(partialTick);
		state.x = frame.at().x;
		state.y = frame.at().y;
		state.z = frame.at().z;
		Set<SuitPart> parts = flight.parts();
		state.part = flight.plan().whole() || parts.isEmpty() ? null : parts.iterator().next();
		state.flicker = 0.9f + 0.2f * (float) Math.sin(state.ageInTicks * 2.3f);
		state.suit = StandingSuit.of(flight::piece, frame.yaw(), state.lightCoords);
		state.suit.xRot = flight.down(partialTick);
		if (state.part != null) {
			Player body = flight.body(partialTick);
			state.tall = body == null ? (float) SuitSentry.TALL : Mth.lerp(frame.air(), StandingSuit.on(state.suit, body, state.part, frame, partialTick), (float) SuitSentry.TALL);
			state.suit.setData(McuRenderData.PLATES, StandingSuit.plates(flight, partialTick));
			return;
		}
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
			StandingSuit.submitPart(state.suit, state.part, state.frame, state.tall, 1, null, entities, pose, collector, camera);
		} else {
			StandingSuit.submit(state.suit, entities, pose, collector, camera);
			jets.submit(state.suit, state.frame, state.flicker, pose, collector);
		}
		super.submit(state, pose, collector, camera);
	}
}
