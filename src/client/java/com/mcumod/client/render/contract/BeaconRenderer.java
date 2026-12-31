package com.mcumod.client.render.contract;

import com.mcumod.phases.contract.entity.FieldBeacon;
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

/** A transmitter on its tripod. It shakes when it is hit, and leans over once it is done for. */
class BeaconRenderer extends EntityRenderer<FieldBeacon, BeaconRenderer.State> {

	private final ItemModelResolver itemModels;

	BeaconRenderer(EntityRendererProvider.Context context) {
		super(context);
		itemModels = context.getItemModelResolver();
		shadowRadius = 0.5f;
	}

	static final class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw, shake, fall;
		boolean isHurt;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(FieldBeacon beacon, State state, float partialTick) {
		super.extractRenderState(beacon, state, partialTick);
		state.yaw = beacon.getYRot(partialTick);
		state.isHurt = beacon.hurtTime > 0 || beacon.deathTime > 0;
		state.shake = beacon.hurtTime > 0 ? (float) Math.sin((beacon.hurtTime - partialTick) * 2) * beacon.hurtTime * 0.4f : 0;
		state.fall = beacon.deathTime > 0 ? Math.min(1, (beacon.deathTime + partialTick) / 20f) : 0;
		itemModels.updateForNonLiving(state.item, ErrandView.model("field_beacon", beacon.holder()), ItemDisplayContext.NONE, beacon);
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, -state.yaw);
		pose.rotateDegrees(Axis.ZP, state.shake + 80 * state.fall * state.fall);
		pose.translate(0, 0.5, 0); // models are centred on their block
		state.item.submit(pose, collector, state.lightCoords, OverlayTexture.pack(0, state.isHurt), state.outlineColor);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
