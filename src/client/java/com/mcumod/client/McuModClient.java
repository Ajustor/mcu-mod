package com.mcumod.client;

import com.mcumod.client.anim.BodyAnim;
import com.mcumod.client.compat.create.ArcMotorClient;
import com.mcumod.client.compat.voicechat.HelmetVoicesClient;
import com.mcumod.client.fx.BeamRenderer;
import com.mcumod.client.fx.CastFxHandler;
import com.mcumod.client.fx.ChannelFx;
import com.mcumod.client.hud.HeroHud;
import com.mcumod.client.input.McuKeyMappings;
import com.mcumod.client.light.DynamicLights;
import com.mcumod.client.render.ArcReactorLayer;
import com.mcumod.client.render.ArmorGantryRenderer;
import com.mcumod.client.render.station.SuitStationRenderer;
import com.mcumod.client.render.CloakLayer;
import com.mcumod.client.render.HulkLayer;
import com.mcumod.client.render.McuRenderData;
import com.mcumod.client.render.SuitArmorRenderer;
import com.mcumod.client.render.SynthezoidRenderer;
import com.mcumod.client.render.ThrownMjolnirRenderer;
import com.mcumod.client.render.ThrownShieldRenderer;
import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase1.entity.Phase1Entities;
import com.mcumod.phases.phase1.item.Costumes;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.stark.StarkBlocks;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Client entrypoint: rendering, HUD, input, FX. No gameplay state lives here. */
public final class McuModClient implements ClientModInitializer {

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public void onInitializeClient() {
		OldWorld.register();
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			helper.register(new com.mcumod.client.render.WebbedLayer(renderer));
			if (renderer instanceof AvatarRenderer avatar) {
				helper.register(new ArcReactorLayer(avatar));
				helper.register(new HulkLayer(avatar, context));
				helper.register(new com.mcumod.client.render.skull.RedFaceLayer(avatar, context));
				helper.register(new com.mcumod.client.render.winter.MetalArmLayer(avatar, context));
				helper.register(new com.mcumod.client.render.symbiote.SymbioteLayer(avatar, context));
				helper.register(new CloakLayer(avatar));
				helper.register(new com.mcumod.client.render.SuitLimbsLayer(avatar, context));
				helper.register(new com.mcumod.client.render.CaseLayer(avatar));
				helper.register(new com.mcumod.client.render.PodLayer(avatar));
				helper.register(new com.mcumod.client.render.UltronBody<AvatarRenderState, PlayerModel>(avatar, context, state -> state.getDataOrDefault(McuRenderData.SYNTHETIC, 0)));
				helper.register(new com.mcumod.client.render.OutfitBody<AvatarRenderState, PlayerModel>(avatar, context, state -> state.getDataOrDefault(McuRenderData.SYNTHETIC, 0)));
				helper.register(new com.mcumod.client.render.InfiniteBody<AvatarRenderState, PlayerModel>(avatar, context, state -> state.getDataOrDefault(McuRenderData.SYNTHETIC, 0)));
				helper.register(new com.mcumod.client.render.StonesLayer<AvatarRenderState, PlayerModel>(avatar));
				helper.register(new SynthezoidRenderer.Cape<AvatarRenderState, PlayerModel>(avatar, context, state -> state.getDataOrDefault(McuRenderData.SYNTHETIC, 0)));
			}
		});
		BlockEntityRendererRegistry.register(Phase1Blocks.ARMOR_GANTRY_ENTITY, ArmorGantryRenderer::new);
		BlockEntityRendererRegistry.register(com.mcumod.phases.phase2.world.AetherBlocks.LIGHT_ENTITY, com.mcumod.client.render.AdriftStonesRenderer::new);
		BlockEntityRendererRegistry.register(com.mcumod.phases.story.world.HydraBlocks.SEARCHLIGHT_ENTITY, com.mcumod.client.render.SearchlightRenderer::new);
		BlockEntityRendererRegistry.register(com.mcumod.phases.story.world.HydraBlocks.ALARM_ENTITY, com.mcumod.client.render.AlarmLampRenderer::new);
		com.mcumod.phases.story.world.SearchlightBlockEntity.shine = com.mcumod.client.render.SearchlightRenderer::shine;
		com.mcumod.client.render.WorldTreeRenderer.register();
		com.mcumod.client.render.SuitPlatformRenderer.register();
		com.mcumod.client.render.SuitRingRenderer.register();
		com.mcumod.client.render.PodStationRenderer.register();
		com.mcumod.client.render.ProductionLineRenderer.register();
		com.mcumod.client.gui.jarvis.LineScreen.register();
		com.mcumod.client.gui.jarvis.WorkshopScreen.register();
		BlockEntityRendererRegistry.register(StarkBlocks.STATION_ENTITY, SuitStationRenderer::new);
		EntityRendererRegistry.register(Phase1Entities.THROWN_SHIELD, ThrownShieldRenderer::new);
		EntityRendererRegistry.register(Phase1Entities.THROWN_MJOLNIR, ThrownMjolnirRenderer::new);
		EntityRendererRegistry.register(Phase1Entities.RESTING_MJOLNIR, com.mcumod.client.render.RestingMjolnirRenderer::new);
		EntityRendererRegistry.register(Phase1Entities.HOLD_THE_LINE, com.mcumod.client.render.HeroThingsRenderer.Wall::new);
		EntityRendererRegistry.register(Phase1Entities.HULK_ROCK, context -> new com.mcumod.client.render.RubbleRenderer<>(context, 1.3f));
		EntityRendererRegistry.register(Phase1Entities.HEAVY_MISSILE, context -> new ThrownItemRenderer<>(context, 0.9f, true));
		EntityRendererRegistry.register(Phase1Entities.MICRO_MISSILE, context -> new ThrownItemRenderer<>(context, 0.5f, true));
		for (SuitDefinition suit : List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III,
				Phase1Suits.MARK_IV, Phase1Suits.MARK_V, Phase1Suits.MARK_VI, Phase1Suits.MARK_VII,
				Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X)) {
			SuitArmorRenderer.register(suit);
		}
		Costumes.ALL.forEach(SuitArmorRenderer::register);
		HulkLayer.register();
		HeroHud.register();
		com.mcumod.client.hud.AstralHud.register();
		com.mcumod.client.hud.MachineHud.register();
		com.mcumod.client.hud.Wheel.register();
		com.mcumod.client.hud.HelmetHud.register();
		com.mcumod.client.assistant.AssistantClient.register();
		Phase2Client.register();
		Phase3Client.register();
		StoryClient.register();
		com.mcumod.client.render.energy.EnergyClient.register();
		com.mcumod.client.render.WakandanRenderer.register();
		com.mcumod.client.render.contract.ErrandView.register();
		InvasionClient.register();
		com.mcumod.client.render.ultron.UltronView.register();
		com.mcumod.client.render.dormammu.DormammuView.register();
		com.mcumod.client.render.hela.HelaView.register();
		com.mcumod.client.render.OrloniRenderer.register();
		com.mcumod.client.render.outriders.OutriderView.register();
		com.mcumod.client.render.thanos.ThanosView.register();
		com.mcumod.client.render.stark.ReactorAim.register();
		com.mcumod.client.render.stark.NewElementGlow.register();
		com.mcumod.client.render.octopus.OctopusClient.register();
		com.mcumod.client.render.falcon.FalconClient.register();
		com.mcumod.client.render.HawkeyeClient.register();
		com.mcumod.client.render.winter.WinterClient.register();
		com.mcumod.client.render.loki.LokiPathClient.register();
		com.mcumod.client.render.chaos.ChaosClient.register();
		com.mcumod.client.render.cosmic.CosmicClient.register();
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			var from = com.mcumod.phases.phase2.stone.StoneOrigin.words(stack);
			if (from != null) lines.add(Math.min(1, lines.size()), from);
		});
		com.mcumod.client.render.symbiote.SymbioteLayer.register();
		com.mcumod.client.render.symbiote.SymbioteRenderers.register();
		com.mcumod.client.render.skull.SkullClient.register();
		com.mcumod.client.render.ParticleAcceleratorRenderer.register();
		com.mcumod.client.render.WorkshopRenderer.register();
		if (FabricLoader.getInstance().isModLoaded("create")) ArcMotorClient.register();
		if (HelmetVoicesClient.PRESENT) HelmetVoicesClient.register();
		McuKeyMappings.register();
		com.mcumod.client.input.ThrowClick.register();
		com.mcumod.client.anim.HammerSpinView.register();
		com.mcumod.client.anim.MatterView.register();
		CastFxHandler.register();
		com.mcumod.client.fx.ComboFx.register();
		ChannelFx.register();
		BeamRenderer.register();
		DynamicLights.register();
		BodyAnim.register();
		com.mcumod.client.anim.FastFlight.register();
		com.mcumod.client.anim.SpiderMotion.register();
		com.mcumod.client.anim.ShoulderView.register();
	}
}
