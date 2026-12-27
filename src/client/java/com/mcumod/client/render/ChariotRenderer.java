package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.invasion.entity.Chariot;
import com.mcumod.phases.invasion.entity.Flyer;
import com.mcumod.phases.invasion.entity.InvasionEntities;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;

/** A chariot of the Chitauri and the two who ride it (tools/gen_invasion.py). */
public class ChariotRenderer extends EntityRenderer<Chariot, ChariotRenderer.State> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/chitauri/chitauri_chariot.png");
	private static final RenderType BODY = RenderTypes.entityCutout(TEXTURE), GLOW = RenderTypes.eyes(McuMod.id("textures/entity/chitauri/chitauri_chariot_glow.png"));
	private static final ModelLayerLocation HULL = new ModelLayerLocation(McuMod.id("chitauri_chariot"), "hull"), CREW = new ModelLayerLocation(McuMod.id("chitauri_chariot"), "crew");
	/** A unit of the model is an eighth of a block, twice that of the game. */
	private static final float SIZE = 2f;

	public static final class State extends EntityRenderState {
		float yaw, pitch, lean;
		boolean hurt, falls, warns;
	}

	static final class Model<S extends EntityRenderState> extends EntityModel<S> {
		Model(ModelPart root) {
			super(root);
		}
	}

	private final Model<State> hull, crew;

	private ChariotRenderer(EntityRendererProvider.Context context) {
		super(context);
		hull = new Model<>(context.bakeLayer(HULL));
		crew = new Model<>(context.bakeLayer(CREW));
		shadowRadius = 1.4f;
	}

	public static void register() {
		for (ModelLayerLocation layer : new ModelLayerLocation[]{HULL, CREW}) ModelLayerRegistry.registerModelLayer(layer, () -> SuitModelLoader.loadShip("chitauri_chariot", layer.layer()));
		EntityRendererRegistry.register(InvasionEntities.CHITAURI_CHARIOT, ChariotRenderer::new);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(Chariot chariot, float partialTick) {
		return super.getBoundingBoxForCulling(chariot, partialTick).inflate(2);
	}

	@Override
	public void extractRenderState(Chariot chariot, State state, float partialTick) {
		super.extractRenderState(chariot, state, partialTick);
		state.yaw = chariot.getYRot(partialTick);
		state.pitch = chariot.getXRot(partialTick);
		state.lean = chariot.lean(partialTick);
		state.hurt = chariot.hurtTime > 0;
		state.falls = chariot.isDeadOrDying();
		state.warns = chariot.action() != Flyer.NONE;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0f, 0.6f + (float) Math.sin(state.ageInTicks * 0.15f) * 0.06f, 0f);
		pose.rotateDegrees(Axis.YP, 180f - state.yaw);
		pose.rotateDegrees(Axis.XP, -state.pitch * 0.7f);
		pose.rotateDegrees(Axis.ZP, -state.lean + (state.falls ? state.ageInTicks * 14 % 360 : 0));
		pose.scale(-SIZE, -SIZE, SIZE);
		pose.translate(0f, 0.25f, 0f);
		int overlay = OverlayTexture.pack(0f, state.hurt);
		for (Model<State> model : java.util.List.of(hull, crew)) collector.submitModel(model, state, pose, BODY, state.lightCoords, overlay, -1, null, state.outlineColor);
		// Its guns flare before they fire.
		int glow = state.warns ? 0xFFFFFFFF : 0xFFB0B0B0;
		for (Model<State> model : java.util.List.of(hull, crew)) collector.submitModel(model, state, pose, GLOW, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glow, null, 0);
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}
}
