package com.mcumod.client;

import com.mcumod.client.gui.JournalScreen;
import com.mcumod.client.gui.LogScreen;
import com.mcumod.client.hud.AlertBanner;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.client.render.LokiDaggerRenderer;
import com.mcumod.client.render.TrooperRenderer;
import com.mcumod.phases.story.LogPayload;
import com.mcumod.phases.story.entity.StoryEntities;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** What one sees of the story. */
final class StoryClient {

	private StoryClient() {
	}

	static void register() {
		TrooperRenderer.register();
		EntityRendererRegistry.register(StoryEntities.LOKI_DAGGER, LokiDaggerRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(LogPayload.TYPE, (payload, context) -> context.client().setScreenAndShow(new LogScreen(payload.place())));
		StoryHud.register();
		JournalScreen.register();
		AlertBanner.register();
	}
}
