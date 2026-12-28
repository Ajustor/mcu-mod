package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.client.render.station.SuitPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mcumod.phases.phase2.entity.SuitSentry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/** The empty suit: a dark inner frame wearing its pieces. */
public class SuitSentryRenderer extends HumanoidMobRenderer<SuitSentry, HumanoidRenderState, HumanoidModel<HumanoidRenderState>> {

	private static final Identifier FRAME = McuMod.id("textures/entity/suit_sentry.png");

	public SuitSentryRenderer(EntityRendererProvider.Context context) {
		super(context, new Frame(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
		addLayer(new HumanoidArmorLayer<>(this,
				ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), HumanoidModel<HumanoidRenderState>::new), context.getEquipmentRenderer()));
	}

	/** Not there once the suit is open: it has to be hollow. */
	private static final class Frame extends HumanoidModel<HumanoidRenderState> {
		Frame(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(HumanoidRenderState state) {
			super.setupAnim(state);
			root().visible = state.getDataOrDefault(McuRenderData.OPENING, 0f) <= 0f && !state.getDataOrDefault(McuRenderData.HOLLOW, false);
		}
	}

	@Override
	public void extractRenderState(SuitSentry sentry, HumanoidRenderState state, float partial) {
		super.extractRenderState(sentry, state, partial);
		state.setData(McuRenderData.OPENING, sentry.openness(partial));
	}

	@Override
	protected void setupRotations(HumanoidRenderState state, PoseStack pose, float bodyRot, float scale) {
		super.setupRotations(state, pose, bodyRot, scale);
		SuitPose held = state.getData(McuRenderData.SUIT_POSE);
		if (held != null) held.lean(pose);
	}

	/** As players are: the suit is the same size with nobody in it. */
	@Override
	protected void scale(HumanoidRenderState state, PoseStack pose) {
		pose.scale(0.9375f, 0.9375f, 0.9375f);
	}

	@Override
	public HumanoidRenderState createRenderState() {
		return new HumanoidRenderState();
	}

	@Override
	public Identifier getTextureLocation(HumanoidRenderState state) {
		return FRAME;
	}
}
