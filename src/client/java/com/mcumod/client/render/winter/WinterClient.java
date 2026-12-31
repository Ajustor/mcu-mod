package com.mcumod.client.render.winter;

import com.mcumod.client.hud.HeroHud;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.winter.Rage;

/** What a super-soldier of the winter serum shows, besides an arm. */
public final class WinterClient {

	private WinterClient() {
	}

	public static void register() {
		MetalArmLayer.register();
		HeroHud.gauge(new HeroHud.Gauge(Rage.GAUGE, 0xFFC9303A, 0xFF7C848F, 0.3f, (player, pool) -> HeroPowers.has(player, Serum.WINTER) && pool.isEnabled(Rage.GAUGE)));
	}
}
