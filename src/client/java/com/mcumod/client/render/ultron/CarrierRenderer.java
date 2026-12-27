package com.mcumod.client.render.ultron;

import com.mcumod.McuMod;
import com.mcumod.client.render.SuitModelLoader;
import com.mcumod.phases.story.entity.Trooper;
import com.mcumod.phases.ultron.entity.UltronDrone;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** The one that carries the others: a hull between two engines (tools/gen_ultron.py). */
class CarrierRenderer extends EntityRenderer<UltronDrone, CarrierRenderer.State> {

	static final ModelLayerLocation LAYER = new ModelLayerLocation(McuMod.id("ultron_carrier"), "hull");
	private static final RenderType BODY = RenderTypes.entityCutout(McuMod.id("textures/entity/ultron/ultron_carrier.png")), GLOW = RenderTypes.eyes(McuMod.id("textures/entity/ultron/ultron_carrier_glow.png"));
	/** A unit of the model is an eighth of a block, twice that of the game. */
	private static final float SIZE = 2f;

	static final class State extends EntityRenderState {
		float yaw, time;
		int action;
		boolean hurt, falls;
	}

	private static final class Hull extends EntityModel<State> {
		Hull(ModelPart root) {
			super(root);
		}
	}

	private final Hull hull;

	CarrierRenderer(EntityRendererProvider.Context context) {
		super(context);
		hull = new Hull(context.bakeLayer(LAYER));
		shadowRadius = 1.1f;
	}

	static net.minecraft.client.model.geom.builders.LayerDefinition layer() {
		return SuitModelLoader.loadShip("ultron_carrier", "hull");
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(UltronDrone one, State state, float partialTick) {
		super.extractRenderState(one, state, partialTick);
		state.yaw = one.getYRot(partialTick);
		state.action = one.action();
		state.time = one.actionTime() + partialTick;
		state.hurt = one.hurtTime > 0;
		state.falls = one.isDeadOrDying();
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
		float in = Mth.clamp(state.time / 12f, 0f, 1f);
		float nose = state.action == UltronDrone.MARK ? 50 * in : state.action == UltronDrone.DIVE ? 70 : state.action == Trooper.DAZED ? 14 : 0;
		float lean = state.action == Trooper.DAZED ? 12 : Mth.sin(state.ageInTicks * 0.08f) * 4;
		pose.pushPose();
		pose.translate(0f, state.action == Trooper.DAZED ? 0.15f : 0.35f + Mth.sin(state.ageInTicks * 0.12f) * 0.08f, 0f);
		pose.rotateDegrees(Axis.YP, 180f - state.yaw);
		pose.rotateDegrees(Axis.XP, -nose);
		pose.rotateDegrees(Axis.ZP, state.falls ? state.ageInTicks * 16 % 360 : lean);
		pose.scale(-SIZE, -SIZE, SIZE);
		out.submitModel(hull, state, pose, BODY, state.lightCoords, OverlayTexture.pack(0f, state.hurt), -1, null, state.outlineColor);
		// Lying on the ground it is dark, but for a flicker.
		boolean dark = state.action == Trooper.DAZED && (int) (state.time / 3) % 4 != 0;
		if (!dark) out.submitModel(hull, state, pose, GLOW, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
		pose.popPose();
		super.submit(state, pose, out, camera);
	}
}
