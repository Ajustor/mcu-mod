package com.mcumod.client;

import com.mcumod.client.hud.AlertBanner;
import com.mcumod.client.hud.StoryHud;
import com.mcumod.client.render.TrooperRenderer;

/** What one sees of the story. */
final class StoryClient {

	private StoryClient() {
	}

	static void register() {
		TrooperRenderer.register();
		StoryHud.register();
		AlertBanner.register();
	}
}
