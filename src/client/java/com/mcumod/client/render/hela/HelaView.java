package com.mcumod.client.render.hela;

import com.mcumod.phases.hela.entity.HelaEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** What one sees of Ragnarok: Hela, her dead, their wolf, her blades, and the sky they come under. */
public final class HelaView {

	private HelaView() {
	}

	public static void register() {
		for (String name : new String[]{"hela", "dead_warrior", "dead_archer", "fenris", "hela_blades"}) ModelLayerRegistry.registerModelLayer(JointedModel.location(name), () -> JointedModel.layer(name));
		EntityRendererRegistry.register(HelaEntities.HELA, HelaRenderer::new);
		EntityRendererRegistry.register(HelaEntities.DEAD_WARRIOR, context -> new DeadRenderer(context, false));
		EntityRendererRegistry.register(HelaEntities.DEAD_ARCHER, context -> new DeadRenderer(context, true));
		EntityRendererRegistry.register(HelaEntities.FENRIS, FenrisRenderer::new);
		EntityRendererRegistry.register(HelaEntities.GROUND_BLADE, BladeRenderers.Ground::new);
		EntityRendererRegistry.register(HelaEntities.THROWN_BLADE, context -> new BladeRenderers.Flying(context, false));
		EntityRendererRegistry.register(HelaEntities.DEAD_ARROW, context -> new BladeRenderers.Flying(context, true));
		RagnarokView.register();
	}
}
