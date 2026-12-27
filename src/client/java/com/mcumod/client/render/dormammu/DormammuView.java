package com.mcumod.client.render.dormammu;

import com.mcumod.phases.dormammu.entity.DormammuEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** What one sees of the fourth act on the side of the Sanctum: the zealots, their rifts and anchors, a breach, and the loop. */
public final class DormammuView {

	private DormammuView() {
	}

	/** Milliseconds a frame spends on his face, on average. */
	public static double cost() {
		return DormammuFace.spent / 1e6;
	}

	public static void register() {
		for (ZealotRenderer.Look look : ZealotRenderer.Look.values()) ModelLayerRegistry.registerModelLayer(look.layer, look::build);
		EntityRendererRegistry.register(DormammuEntities.ZEALOT, context -> new ZealotRenderer<>(context, ZealotRenderer.Look.ZEALOT, 1f));
		EntityRendererRegistry.register(DormammuEntities.ADEPT, context -> new ZealotRenderer<>(context, ZealotRenderer.Look.ZEALOT_ADEPT, 1f));
		EntityRendererRegistry.register(DormammuEntities.KAECILIUS, context -> new ZealotRenderer<>(context, ZealotRenderer.Look.KAECILIUS, 1.06f));
		EntityRendererRegistry.register(DormammuEntities.ANCHOR, ThingRenderers.Anchor::new);
		EntityRendererRegistry.register(DormammuEntities.RIFT, ThingRenderers.Rift::new);
		EntityRendererRegistry.register(DormammuEntities.SHARD, ThingRenderers.Shard::new);
		EntityRendererRegistry.register(DormammuEntities.BLADES, ThingRenderers.Blades::new);
		EntityRendererRegistry.register(DormammuEntities.FOLD, FoldRenderer::new);
		BreachFx.register();
		LoopFx.presence = new DormammuFace();
		LoopFx.register();
	}
}
