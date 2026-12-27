package com.mcumod.client;

import com.mcumod.client.render.ChariotRenderer;
import com.mcumod.client.render.ChitauriRenderer;
import com.mcumod.client.render.LeviathanRenderer;
import com.mcumod.client.render.invasion.SkyHoleView;

/** What one sees of the invasion. */
final class InvasionClient {

	private InvasionClient() {
	}

	static void register() {
		SkyHoleView.register();
		ChitauriRenderer.register();
		ChariotRenderer.register();
		LeviathanRenderer.register();
	}
}
