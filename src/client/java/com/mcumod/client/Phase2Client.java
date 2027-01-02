package com.mcumod.client;

import net.minecraft.world.entity.player.Player;
import com.mcumod.client.gui.SkillScreen;
import com.mcumod.core.network.RenounceRefusedPayload;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.core.progression.HeroPowers;
import com.mcumod.phases.loki.LokiPath;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.mcumod.core.network.OpenStartPayload;
import com.mcumod.client.gui.StartScreen;
import com.mcumod.client.fx.MysticFx;
import com.mcumod.client.fx.Phase2Fx;
import com.mcumod.client.fx.SuitFx;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.station.FlyingSuitPieceRenderer;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.client.render.SuitCarrierRenderer;
import com.mcumod.client.render.SuitSentryRenderer;
import com.mcumod.client.render.station.SuitFlightRenderer;
import com.mcumod.client.fx.ThrusterFx;
import com.mcumod.client.gui.DestinationScreen;
import com.mcumod.client.gui.BodiesScreen;
import com.mcumod.client.gui.DisguiseScreen;
import com.mcumod.client.render.DisguisedFaces;
import com.mcumod.phases.phase2.synth.Disguise;
import com.mcumod.phases.phase2.synth.SynthBodies;
import com.mcumod.client.render.portal.ForeignWorlds;
import com.mcumod.client.render.portal.LivePortals;
import com.mcumod.core.network.OpenDestinationsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.mcumod.client.render.portal.PortalView;
import com.mcumod.client.render.portal.SlingPortalRenderer;
import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.dimension.Ghosts;
import com.mcumod.core.network.GhostsPayload;
import com.mcumod.core.network.ZonesPayload;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.zone.FrozenZones;
import com.mcumod.phases.phase2.ability.StoneAbilities;
import com.mcumod.phases.phase2.entity.Phase2Entities;
import com.mcumod.phases.phase2.entity.SlingPortal;
import com.mcumod.phases.phase2.entity.SuitAloft;
import com.mcumod.phases.phase2.entity.SuitCarrier;
import com.mcumod.client.gui.GearScreen;
import com.mcumod.phases.phase2.gear.Gear;
import com.mcumod.phases.phase2.item.Phase2Items;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** Client side of Phase 2. */
final class Phase2Client {

	private static List<String> choosing;

	private Phase2Client() {
	}

	static void register() {
		EntityRendererRegistry.register(Phase2Entities.SLING_PORTAL, SlingPortalRenderer::new);
		EntityRendererRegistry.register(com.mcumod.phases.multiverse.MultiverseModule.SKY_RIFT, com.mcumod.client.render.multiverse.SkyRiftRenderer::new);
		EntityRendererRegistry.register(Phase2Entities.RETURN_PORTAL, com.mcumod.client.render.portal.ReturnPortalRenderer::new);
		EntityRendererRegistry.register(Phase2Entities.FLYING_SUIT_PIECE, FlyingSuitPieceRenderer::new);
		SuitAloft.trail = ThrusterFx::trail;
		com.mcumod.client.render.SynthezoidRenderer.register();
		EntityRendererRegistry.register(Phase2Entities.SUIT_CARRIER, SuitCarrierRenderer::new);
		EntityRendererRegistry.register(Phase2Entities.RESTRAINT, com.mcumod.client.render.RestraintRenderer::new);
		EntityRendererRegistry.register(Phase2Entities.SHIELD_TURRET, com.mcumod.client.render.HeroThingsRenderer.Turret::new);
		EntityRendererRegistry.register(Phase2Entities.SUIT_SENTRY, SuitSentryRenderer::new);
		SuitSentryRenderer.register();
		EntityRendererRegistry.register(Phase2Entities.SUIT_FLIGHT, SuitFlightRenderer::new);
		SuitArmorRenderer.registerLining();
		com.mcumod.client.anim.SuitStep.register();
		com.mcumod.client.anim.CaseStep.register();
		com.mcumod.client.anim.PodStep.register();
		for (SuitDefinition suit : List.of(Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase2Suits.HULKBUSTER, Phase2Suits.CLOAK)) SuitArmorRenderer.register(suit);

		HeroHud.gauge(new HeroHud.Gauge(ResourceType.MYSTIC_MANA, 0xFFFFB12E, 0xFFFF6A3D, 0.15f, (p, pool) -> !isGreen(p) && !com.mcumod.client.render.chaos.ChaosClient.isRed(p)
				&& (pool.ratio(ResourceType.MYSTIC_MANA) < 1f || p.isHolding(Phase2Items.SLING_RING) || Gear.wears(p, Phase2Items.SLING_RING))));
		HeroHud.gauge(new HeroHud.Gauge(ResourceType.MYSTIC_MANA, 0xFF000000 | LokiPath.EMERALD, 0xFFFF6A3D, 0.15f, (p, pool) -> isGreen(p) && pool.ratio(ResourceType.MYSTIC_MANA) < 1f));
		HeroHud.gauge(new HeroHud.Gauge(StoneAbilities.OVERLOAD, 0xFFB45CFF, 0xFFB45CFF, 0f, (p, pool) ->
				pool.ratio(StoneAbilities.OVERLOAD) > 0f));

		DynamicLights.provider(e -> e instanceof SlingPortal ? 13 : e instanceof SuitCarrier carrier && (carrier.isFlying() || carrier.isOpen() || carrier.isPod()) ? 11 : 0);

		ClientPlayNetworking.registerGlobalReceiver(GhostsPayload.TYPE, (payload, context) -> Ghosts.set(payload.ids()));
		OldWorld.forget(() -> Ghosts.set(java.util.List.of()));
		ClientPlayNetworking.registerGlobalReceiver(ZonesPayload.TYPE, (payload, context) -> FrozenZones.receive(payload.zones()));
		OldWorld.forget(() -> FrozenZones.receive(List.of()));
		GearScreen.register();
		net.minecraft.client.gui.screens.MenuScreens.register(com.mcumod.phases.stark.menu.AcceleratorMenu.TYPE, com.mcumod.client.gui.machine.AcceleratorScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(com.mcumod.phases.phase3.nidavellir.CrucibleMenu.TYPE, com.mcumod.client.gui.machine.CrucibleScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(com.mcumod.phases.wakanda.block.BenchMenu.TYPE, com.mcumod.client.gui.machine.BenchScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(com.mcumod.phases.stark.menu.ReactorMenu.TYPE, com.mcumod.client.gui.machine.ReactorScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(com.mcumod.phases.phase3.space.CompressorMenu.TYPE, com.mcumod.client.gui.machine.CompressorScreen::new);
		net.minecraft.client.gui.screens.MenuScreens.register(com.mcumod.phases.phase2.synth.CradleMenu.TYPE, com.mcumod.client.gui.machine.CradleScreen::new);
		MysticFx.register();
		Phase2Fx.register();
		SuitFx.register();
		com.mcumod.client.fx.ArtilleryFx.register();
		PortalView.register();
		LivePortals.register();
		ForeignWorlds.register();
		// Asked while the world is still loading: shown once there is something behind it.
		ClientPlayNetworking.registerGlobalReceiver(OpenStartPayload.TYPE, (payload, context) -> choosing = payload.open());
		ClientPlayNetworking.registerGlobalReceiver(RenounceRefusedPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof SkillScreen skills) skills.refused(payload);
		});
		OldWorld.forget(() -> choosing = null);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (choosing == null || client.player == null || client.gui.screen() != null || client.gui.overlay() != null) return;
			StartScreen screen = new StartScreen(choosing);
			choosing = null;
			client.setScreenAndShow(screen);
		});
		ClientPlayNetworking.registerGlobalReceiver(OpenDestinationsPayload.TYPE, (payload, context) ->
				context.client().setScreenAndShow(new DestinationScreen()));
		ClientPlayNetworking.registerGlobalReceiver(com.mcumod.phases.multiverse.BreacherPayload.TYPE, (payload, context) -> com.mcumod.client.gui.BreacherScreen.receive(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(Disguise.Open.TYPE, (payload, context) -> context.client().setScreenAndShow(new DisguiseScreen()));
		ClientPlayNetworking.registerGlobalReceiver(SynthBodies.Open.TYPE, (payload, context) -> context.client().setScreenAndShow(new BodiesScreen(payload.rows())));
		ClientPlayNetworking.registerGlobalReceiver(Disguise.Faces.TYPE, (payload, context) -> DisguisedFaces.set(payload.worn()));
		OldWorld.forget(() -> DisguisedFaces.set(java.util.Map.of()));
	}

	/** The magic of Loki, for whoever knows no other. */
	private static boolean isGreen(Player player) {
		return HeroPowers.has(player, LokiPath.PATH) && !HeroPowers.has(player, MysticAbilities.PATH);
	}
}
