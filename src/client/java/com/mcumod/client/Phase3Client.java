package com.mcumod.client;

import com.mcumod.client.anim.OwnWeapons;
import com.mcumod.client.anim.SuitLimbs;
import com.mcumod.client.fx.BifrostFx;
import com.mcumod.client.fx.NanoFx;
import com.mcumod.client.fx.StarForgeFx;
import com.mcumod.phases.phase3.ability.NanoSuit;
import com.mcumod.client.fx.Phase3Fx;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.render.AsgardianRenderer;
import com.mcumod.client.render.BenatarRenderer;
import com.mcumod.client.render.PymAntRenderer;
import com.mcumod.client.hud.SpaceHud;
import com.mcumod.client.render.AsteroidSky;
import com.mcumod.client.render.ScoutDroneRenderer;
import com.mcumod.client.render.ShipCrossing;
import com.mcumod.client.render.StarRenderer;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.client.render.SuitLimbsLayer;
import com.mcumod.client.render.outworld.OutworldRenderer;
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
		com.mcumod.phases.rival.Trophies.ALL.forEach(SuitArmorRenderer::register);
		// Grey while there is not enough to let out.
		HeroHud.gauge(new HeroHud.Gauge(PantherAbilities.KINETIC, 0xFFA66BFF, 0xFF6E6880, PantherAbilities.MIN_BURST / PantherAbilities.KINETIC.max(), (p, pool) -> true));
		HeroHud.gauge(new HeroHud.Gauge(NanoSuit.NANITES, 0xFFE8C15A, 0xFFFF6A3D, 0.15f, (p, pool) -> true));
		NanoFx.register();
		com.mcumod.client.gui.StonePouchMouse.register();
		BifrostFx.register();
		StarForgeFx.register();
		StarRenderer.register();
		PymAntRenderer.register();
		EntityRendererRegistry.register(Phase3Entities.PYM_ANT, PymAntRenderer::new);
		EntityRendererRegistry.register(Phase3Entities.PYM_DISC, context -> new ThrownItemRenderer<>(context, 0.6f, true));
		EntityRendererRegistry.register(Phase3Entities.SWARM_DART, context -> new ThrownItemRenderer<>(context, 0.4f, true));
		EntityRendererRegistry.register(Phase3Entities.WEB_GRENADE, context -> new ThrownItemRenderer<>(context, 0.7f, false));
		ScoutDroneRenderer.register();
		EntityRendererRegistry.register(Phase3Entities.GROWN_PEBBLE, context -> new com.mcumod.client.render.RubbleRenderer<>(context, 3.4f, com.mcumod.phases.phase3.entity.GrownPebble::grown));
		EntityRendererRegistry.register(Phase3Entities.WEB_TRAP, com.mcumod.client.render.WebTrapRenderer::new);
		EntityRendererRegistry.register(Phase3Entities.SCOUT_DRONE, ScoutDroneRenderer::new);
		SuitLimbsLayer.register();
		SuitLimbs.register();
		OwnWeapons.register();
		ShipCrossing.register();
		AsteroidSky.register();
		SpaceHud.register();
		BenatarRenderer.register();
		EntityRendererRegistry.register(Phase3Entities.BENATAR, BenatarRenderer::new);
		AsgardianRenderer.register();
		com.mcumod.client.render.FolkRenderer.register();
		com.mcumod.client.gui.BountyScreen.register();
		com.mcumod.client.gui.CrewScreen.register();
		OutworldRenderer.register();
		Phase3Fx.register();
	}
}
