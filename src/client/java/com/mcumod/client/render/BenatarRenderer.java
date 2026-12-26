package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.space.Benatar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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

/** The Benatar (tools/gen_benatar.py). It leans around the eyes of its pilot, so that the cabin stays around those aboard. */
public class BenatarRenderer extends EntityRenderer<Benatar, BenatarRenderer.State> {

	private static final Identifier TEXTURE = McuMod.id("textures/entity/benatar.png");
	private static final RenderType BODY = RenderTypes.entityCutout(TEXTURE), GLASS = RenderTypes.entityTranslucent(TEXTURE),
			GLOW = RenderTypes.entityTranslucentEmissive(McuMod.id("textures/entity/benatar_emissive.png"));
	private static final ModelLayerLocation HULL = layer("hull"), GEAR = layer("gear"), CANOPY = layer("glass");
	/** A unit of the model is an eighth of a block, twice that of the game. */
	private static final float SIZE = 2f;
	private static final float EYES = 2.3f, AHEAD = 0.7f;

	public static final class State extends EntityRenderState {
		float yaw, pitch, roll, thrust, panes;
		boolean wreck, landed;
	}

	private static final class Model extends EntityModel<State> {
		Model(ModelPart root) {
			super(root);
		}
	}

	private final Model hull, gear, glass;

	public BenatarRenderer(EntityRendererProvider.Context context) {
		super(context);
		hull = new Model(context.bakeLayer(HULL));
		gear = new Model(context.bakeLayer(GEAR));
		glass = new Model(context.bakeLayer(CANOPY));
		shadowRadius = 3f;
	}

	private static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(McuMod.id("benatar"), name);
	}

	public static void register() {
		for (ModelLayerLocation layer : new ModelLayerLocation[]{HULL, GEAR, CANOPY}) {
			ModelLayerRegistry.registerModelLayer(layer, () -> SuitModelLoader.loadShip("benatar", layer.layer()));
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	protected AABB getBoundingBoxForCulling(Benatar ship, float partialTick) {
		return super.getBoundingBoxForCulling(ship, partialTick).inflate(6);
	}

	@Override
	public void extractRenderState(Benatar ship, State state, float partialTick) {
		super.extractRenderState(ship, state, partialTick);
		state.yaw = ship.getYRot(partialTick);
		state.pitch = ship.getXRot(partialTick);
		state.roll = ship.roll(partialTick);
		state.thrust = ship.thrust(partialTick);
		state.panes = SpaceView.panes(ship, state.y);
		state.wreck = ship.isWreck();
		state.landed = ship.onGround();
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, 180f - state.yaw);
		if (state.wreck) { // sunk on one side, the bow in the ground
			pose.translate(0f, -0.35f, 0f);
			pose.rotateDegrees(Axis.XP, -9f);
			pose.rotateDegrees(Axis.ZP, 11f);
		} else {
			pose.translate(0f, EYES, -AHEAD);
			pose.rotateDegrees(Axis.XP, -state.pitch);
			pose.rotateDegrees(Axis.ZP, -state.roll);
			pose.translate(0f, -EYES, AHEAD);
		}
		pose.scale(-SIZE, -SIZE, SIZE);
		int dull = state.wreck ? 0xFF8A8078 : 0xFFFFFFFF;
		submit(hull, state, pose, collector, BODY, state.lightCoords, dull);
		if (state.landed || state.wreck) submit(gear, state, pose, collector, BODY, state.lightCoords, dull);
		if (!state.wreck) {
			int alpha = (int) (255 * Math.min(1f, 0.35f + state.thrust));
			submit(hull, state, pose, collector, GLOW, LightCoordsUtil.FULL_BRIGHT, alpha << 24 | 0xFFFFFF);
			if (state.panes > 0) submit(glass, state, pose, collector, GLASS, state.lightCoords, (int) (255 * state.panes) << 24 | 0xFFFFFF);
		}
		pose.popPose();
		super.submit(state, pose, collector, camera);
	}

	private static void submit(Model model, State state, PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, int colour) {
		collector.submitModel(model, state, pose, type, light, OverlayTexture.NO_OVERLAY, colour, null, state.outlineColor);
	}
}
