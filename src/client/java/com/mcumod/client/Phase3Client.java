package com.mcumod.client;

import com.mcumod.client.fx.Phase3Fx;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.item.Phase3Suits;

/** Client side of Phase 3. */
final class Phase3Client {

	private Phase3Client() {
	}

	static void register() {
		Phase3Suits.ALL.forEach(SuitArmorRenderer::register);
		// Grey while there is not enough to let out.
		HeroHud.gauge(new HeroHud.Gauge(PantherAbilities.KINETIC, 0xFFA66BFF, 0xFF6E6880, PantherAbilities.MIN_BURST / PantherAbilities.KINETIC.max(), (p, pool) -> true));
		Phase3Fx.register();
	}
}
