package com.mcumod.client.render;

import com.mcumod.McuMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Webs around whoever is held by them, whatever their shape: the body drawn once more in threads. */
public class WebbedLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {

	private static final Identifier WEBS = McuMod.id("textures/entity/webbed.png");

	public WebbedLayer(RenderLayerParent<S, M> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
		if (state.isInvisible || !Boolean.TRUE.equals(state.getData(McuRenderData.WEBBED))) return;
		renderColoredCutoutModel(getParentModel(), WEBS, pose, collector, light, state, -1, 2);
	}
}
