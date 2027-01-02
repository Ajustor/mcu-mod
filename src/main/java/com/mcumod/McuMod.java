package com.mcumod;

import com.mcumod.core.Leaving;
import com.mcumod.core.McuSounds;
import com.mcumod.compat.create.ArcMotor;
import com.mcumod.core.McuConfig;
import com.mcumod.core.attachment.McuAttachments;
import com.mcumod.core.combat.FallGuard;
import com.mcumod.core.network.McuNetworking;
import com.mcumod.core.phase.ModPhases;
import com.mcumod.core.progression.HeroExperience;
import com.mcumod.core.progression.McuCommands;
import com.mcumod.core.zone.FrozenZones;
import com.mcumod.phases.FiveKeys;
import com.mcumod.phases.McuTabs;
import com.mcumod.phases.StartingPower;
import com.mcumod.phases.phase1.Phase1Module;
import com.mcumod.phases.phase2.Phase2Module;
import com.mcumod.phases.phase3.Phase3Module;
import com.mcumod.phases.invasion.InvasionModule;
import com.mcumod.phases.stark.StarkModule;
import com.mcumod.phases.story.StoryModule;
import com.mcumod.phases.hela.HelaModule;
import com.mcumod.phases.outriders.OutriderModule;
import com.mcumod.phases.thanos.ThanosModule;
import com.mcumod.phases.ultron.UltronModule;
import com.mcumod.phases.wakanda.WakandaModule;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entrypoint (client + dedicated server). No rendering code may be referenced from here. */
public final class McuMod implements ModInitializer {

	public static final String MOD_ID = "mcu";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		McuAttachments.bootstrap();
		McuNetworking.register();
		McuSounds.register();
		Leaving.register();
		HeroExperience.register();
		FallGuard.register();
		FrozenZones.register();
		com.mcumod.core.energy.EnergyModule.register();
		McuCommands.register();
		// Phases in chronological order. Phase 2+ modules are appended here as they ship.
		ModPhases.bootstrap(List.of(new Phase1Module(), new Phase2Module(), new Phase3Module()));
		StoryModule.register();
		com.mcumod.phases.side.Sides.register();
		com.mcumod.phases.contract.Contracts.register();
		InvasionModule.register();
		UltronModule.register();
		WakandaModule.register();
		com.mcumod.phases.dormammu.DormammuModule.register();
		HelaModule.register();
		OutriderModule.register();
		ThanosModule.register();
		StarkModule.register();
		com.mcumod.phases.octopus.OctopusModule.register();
		com.mcumod.phases.falcon.FalconModule.register();
		com.mcumod.phases.hawkeye.HawkeyeModule.register();
		com.mcumod.phases.loki.LokiModule.register();
		com.mcumod.phases.chaos.ChaosModule.register();
		com.mcumod.phases.cosmic.CosmicModule.register();
		com.mcumod.phases.multiverse.MultiverseModule.register();
		com.mcumod.phases.symbiote.SymbioteModule.register();
		com.mcumod.phases.skull.SkullModule.register();
		com.mcumod.phases.winter.WinterModule.register();
		com.mcumod.phases.rival.RivalModule.register();
		com.mcumod.phases.combo.TeamCombos.register(); // after whoever may refuse a blow
		if (FabricLoader.getInstance().isModLoaded("create")) ArcMotor.register();
		McuTabs.register(); // after every item
		McuConfig.load();
		StartingPower.register();
		FiveKeys.register();
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
