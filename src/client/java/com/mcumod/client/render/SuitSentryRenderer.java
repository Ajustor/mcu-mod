package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mcumod.phases.phase2.entity.SuitSentry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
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
		super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5f);
		addLayer(new HumanoidArmorLayer<>(this,
				ArmorModelSet.bake(ModelLayers.ZOMBIE_ARMOR, context.getModelSet(), HumanoidModel<HumanoidRenderState>::new), context.getEquipmentRenderer()));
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
