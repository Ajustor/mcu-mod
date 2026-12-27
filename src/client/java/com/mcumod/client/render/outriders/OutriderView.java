package com.mcumod.client.render.outriders;

import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.phases.outriders.entity.OutriderEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** What one sees of the assault on Wakanda: the Outriders, those who lead them, their ships. The sky is {@link DuskSky}. */
public final class OutriderView {

	private OutriderView() {
	}

	public static void register() {
		for (String name : new String[]{"outrider", "cull_obsidian", "proxima", "needle_ship", "chain_hammer"}) ModelLayerRegistry.registerModelLayer(JointedModel.location(name), () -> JointedModel.layer(name));
		EntityRendererRegistry.register(OutriderEntities.OUTRIDER, OutriderRenderer::new);
		EntityRendererRegistry.register(OutriderEntities.CULL_OBSIDIAN, LieutenantRenderers.Giant::new);
		EntityRendererRegistry.register(OutriderEntities.PROXIMA, LieutenantRenderers.Lance::new);
		EntityRendererRegistry.register(OutriderEntities.SHIP, FlyingRenderers.Ship::new);
		EntityRendererRegistry.register(OutriderEntities.HAMMER, FlyingRenderers.Hammer::new);
		EntityRendererRegistry.register(OutriderEntities.THROWN_SPEAR, FlyingRenderers.Spear::new);
	}
}
