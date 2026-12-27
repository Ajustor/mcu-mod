package com.mcumod.client.render.thanos;

import com.mcumod.client.render.hela.JointedModel;
import com.mcumod.phases.thanos.entity.ThanosEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** What one sees of the fight on Titan. */
public final class ThanosView {

	private ThanosView() {
	}

	public static void register() {
		for (String name : new String[]{"thanos", "falling_moon"}) ModelLayerRegistry.registerModelLayer(JointedModel.location(name), () -> JointedModel.layer(name));
		EntityRendererRegistry.register(ThanosEntities.THANOS, context -> new ThanosRenderers.Body<>(context, false));
		EntityRendererRegistry.register(ThanosEntities.DOUBLE, context -> new ThanosRenderers.Body<>(context, true));
		EntityRendererRegistry.register(ThanosEntities.FALLING_MOON, ThanosRenderers.Moon::new);
		EntityRendererRegistry.register(ThanosEntities.HURLED_BLADE, context -> new ThanosRenderers.Blade<>(context, 1.5f));
		EntityRendererRegistry.register(ThanosEntities.THROWN_BLADE, context -> new ThanosRenderers.Blade<>(context, 1.1f));
	}
}
