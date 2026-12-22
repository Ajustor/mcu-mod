package com.mcumod.phases.phase1.world;

import com.mcumod.McuMod;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep.Decoration;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * World generation. Shapes that need code are the features here; what goes where (size, rarity, height) is data in
 * {@code data/mcu/worldgen}, written by tools/gen_worldgen.py.
 */
public final class Phase1Features {

	private Phase1Features() {
	}

	public static void register() {
		type("mjolnir_crater", MjolnirCraterFeature.CODEC);
		type("vibranium_meteorite", VibraniumMeteoriteFeature.CODEC);
		type("tesseract_shrine", TesseractShrineFeature.CODEC);

		for (String ore : List.of("ore_palladium", "ore_titanium")) {
			BiomeModifications.addFeature(BiomeSelectors.foundInOverworld(), Decoration.UNDERGROUND_ORES, placed(ore));
		}
		// Titanium loves mountains; vibranium only fell on Wakanda.
		BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_MOUNTAIN), Decoration.UNDERGROUND_ORES, placed("ore_titanium_mountain"));
		var wakanda = BiomeSelectors.tag(BiomeTags.IS_SAVANNA).or(BiomeSelectors.tag(BiomeTags.IS_JUNGLE));
		BiomeModifications.addFeature(wakanda, Decoration.UNDERGROUND_ORES, placed("ore_vibranium"));
		BiomeModifications.addFeature(wakanda, Decoration.SURFACE_STRUCTURES, placed("vibranium_meteorite"));
		// New Mexico desert for the hammer, cold Norway for the cube.
		BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_BADLANDS)
				.or(BiomeSelectors.includeByKey(Biomes.DESERT, Biomes.PLAINS)), Decoration.SURFACE_STRUCTURES, placed("mjolnir_crater"));
		BiomeModifications.addFeature(BiomeSelectors.tag(BiomeTags.IS_TAIGA)
				.or(BiomeSelectors.includeByKey(Biomes.SNOWY_PLAINS)), Decoration.SURFACE_STRUCTURES, placed("tesseract_shrine"));
	}

	private static void type(String name, MapCodec<? extends Feature> codec) {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, McuMod.id(name), codec);
	}

	private static ResourceKey<PlacedFeature> placed(String name) {
		return ResourceKey.create(Registries.PLACED_FEATURE, McuMod.id(name));
	}
}
