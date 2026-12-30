package com.mcumod.phases.story;

import com.mcumod.McuMod;
import com.mcumod.core.alert.Alerts;
import com.mcumod.phases.story.entity.StoryEntities;
import com.mcumod.phases.story.item.Illusion;
import com.mcumod.phases.story.item.InsigniaItem;
import com.mcumod.phases.story.item.StoryItems;
import com.mcumod.phases.story.world.DroneFactoryFeature;
import com.mcumod.phases.story.world.GlassTowerFeature;
import com.mcumod.phases.story.world.Hosts;
import com.mcumod.phases.story.world.HydraBlocks;
import com.mcumod.phases.story.world.HydraFortressFeature;
import com.mcumod.phases.story.world.HydraLaboratoryFeature;
import com.mcumod.phases.story.world.HydraOutpostFeature;
import com.mcumod.phases.story.world.PegasusFeature;
import com.mcumod.phases.story.world.ShieldOutpostFeature;
import com.mcumod.phases.story.world.SokoviaFeature;
import com.mcumod.phases.story.world.SokoviaHouseFeature;
import com.mcumod.phases.story.world.StoryBlocks;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.feature.Feature;

/** The story that runs through the phases: missions, those who give them and those in the way. */
public final class StoryModule {

	private StoryModule() {
	}

	public static void register() {
		StoryItems.bootstrap();
		StoryBlocks.bootstrap();
		HydraBlocks.bootstrap();
		StoryEntities.bootstrap();
		type("shield_outpost", ShieldOutpostFeature.CODEC);
		type("hydra_outpost", HydraOutpostFeature.CODEC);
		type("hydra_laboratory", HydraLaboratoryFeature.CODEC);
		type("hydra_fortress", HydraFortressFeature.CODEC);
		type("pegasus", PegasusFeature.CODEC);
		type("glass_tower", GlassTowerFeature.CODEC);
		type("drone_factory", DroneFactoryFeature.CODEC);
		type("sokovia", SokoviaFeature.CODEC);
		type("sokovia_house", SokoviaHouseFeature.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(LogPayload.TYPE, LogPayload.CODEC);
		Alerts.register();
		Stories.register();
		Speech.register();
		StoryCommands.register();
		Illusion.register();
		InsigniaItem.register();
		com.mcumod.phases.side.Vows.register();
		Hosts.register();
	}

	private static void type(String name, MapCodec<? extends Feature> codec) {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, McuMod.id(name), codec);
	}
}
