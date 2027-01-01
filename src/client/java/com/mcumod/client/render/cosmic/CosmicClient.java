package com.mcumod.client.render.cosmic;

import com.mcumod.client.hud.HeroHud;
import com.mcumod.phases.cosmic.CosmicPath;

/** The path of the star in the game of each player. */
public final class CosmicClient {

	private CosmicClient() {
	}

	public static void register() {
		CosmicLight.register();
		HeroHud.gauge(new HeroHud.Gauge(CosmicPath.ENERGY, 0xFF000000 | CosmicPath.AMBER, 0xFF000000 | CosmicPath.VIOLET, 0.12f, (p, pool) -> pool.isEnabled(CosmicPath.ENERGY)));
	}
}
