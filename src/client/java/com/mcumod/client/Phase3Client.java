package com.mcumod.client;

import com.mcumod.client.fx.Phase3Fx;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.render.PymAntRenderer;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.phases.phase3.ability.PantherAbilities;
import com.mcumod.phases.phase3.entity.Phase3Entities;
import com.mcumod.phases.phase3.item.Phase3Suits;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

/** Client side of Phase 3. */
final class Phase3Client {

	private Phase3Client() {
	}

	static void register() {
		Phase3Suits.ALL.forEach(SuitArmorRenderer::register);
		// Grey while there is not enough to let out.
		HeroHud.gauge(new HeroHud.Gauge(PantherAbilities.KINETIC, 0xFFA66BFF, 0xFF6E6880, PantherAbilities.MIN_BURST / PantherAbilities.KINETIC.max(), (p, pool) -> true));
		PymAntRenderer.register();
		EntityRendererRegistry.register(Phase3Entities.PYM_ANT, PymAntRenderer::new);
		EntityRendererRegistry.register(Phase3Entities.PYM_DISC, context -> new ThrownItemRenderer<>(context, 0.6f, true));
		Phase3Fx.register();
	}
}
