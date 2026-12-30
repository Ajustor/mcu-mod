package com.mcumod.core.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;

/** The land of real worlds, without the game: how many of the spots drawn for a place, in a biome of its own, find one that holds it. */
public final class LandSurvey {

	private static final HolderLookup.Provider GAME = VanillaRegistries.createWorldLookup();
	private static final Holder<NoiseGeneratorSettings> SETTINGS = GAME.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
	private static final LevelHeightAccessor TALL = LevelHeightAccessor.create(-64, 384);

	public static final long[] SEEDS = {1, 42, 20260101};

	/** @param set of structures it is drawn with, whose name is that of a file; that of the structure itself if it is in none for now */
	public record Asked(String name, String set, Place place) {
	}

	/** @param drawn in the right biome, @param heights asked of the generator for each, @param far from the spot drawn, on average */
	public record Answer(String name, int drawn, int refused, int moved, double far, double heights, double ms, double worst, List<Site.Spot> spots) {

		public double share() {
			return (double) refused / Math.max(1, drawn);
		}
	}

	private final long seed;
	private long asks;
	private final NoiseBasedChunkGenerator generator = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(GAME.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)), SETTINGS);
	private final RandomState random;
	private final BiomeResolver biomes;
	private final DensityFunction depth = SETTINGS.value().noiseRouter().depth();

	public LandSurvey(long seed) {
		this.seed = seed;
		random = RandomState.create(GAME.lookupOrThrow(Registries.NOISE), seed, SETTINGS.value());
		biomes = generator.getBiomeSource().createResolver(random.createClimateSampler(net.minecraft.world.level.levelgen.densityfunction.SamplerContext.EMPTY_UNCACHED));
	}

	static JsonObject read(String path) {
		try (var in = LandSurvey.class.getClassLoader().getResourceAsStream(path)) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void biomes(String tag, Set<String> into) {
		String[] id = tag.split(":");
		for (JsonElement one : read("data/" + id[0] + "/tags/worldgen/biome/" + id[1] + ".json").getAsJsonArray("values")) {
			String name = one.isJsonObject() ? one.getAsJsonObject().get("id").getAsString() : one.getAsString();
			if (name.startsWith("#")) biomes(name.substring(1), into);
			else into.add(name);
		}
	}

	public int top(int x, int z) {
		asks++;
		return generator.getFirstFreeHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, TALL, random);
	}

	private Holder<Biome> biome(int x, int y, int z) {
		return biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
	}

	private Site.Land land(Set<String> wanted) {
		return new Site.Land() {
			@Override
			public int top(int x, int z) {
				return LandSurvey.this.top(x, z);
			}

			@Override
			public int floor(int x, int z) {
				int top = top(x, z);
				if (top > sea()) return top;
				var column = generator.getBaseColumn(x, z, TALL, random);
				while (!column.getBlock(top - 1).getFluidState().isEmpty()) top--;
				return top;
			}

			@Override
			public double about(int x, int z) {
				return random.sampleBlockValueUncached(depth, x, 0, z) * 128 + 2.2;
			}

			@Override
			public boolean belongs(int x, int y, int z) {
				Holder<Biome> there = biome(x, y, z);
				return wanted.contains(there.getRegisteredName()) && !there.is(Biomes.ERODED_BADLANDS);
			}

			@Override
			public int sea() {
				return generator.getSeaLevel();
			}
		};
	}

	/** @param many spots in the right biome to look at, from the middle of the world outwards */
	public Answer ask(Asked asked, int many) {
		String set = "data/mcu/worldgen/structure_set/" + asked.set + ".json";
		boolean drawnAlone = LandSurvey.class.getClassLoader().getResource(set) == null;
		JsonObject placement = drawnAlone ? read("data/mcu/worldgen/structure/" + asked.name + ".json") : read(set).getAsJsonObject("placement");
		var spread = new RandomSpreadStructurePlacement(placement.get("spacing").getAsInt(), placement.get("separation").getAsInt(), RandomSpreadType.LINEAR, drawnAlone ? asked.name.hashCode() & Integer.MAX_VALUE : placement.get("salt").getAsInt());
		Set<String> wanted = new HashSet<>();
		biomes("mcu:has_structure/" + asked.name, wanted);
		Site.Land land = land(wanted);
		int drawn = 0, refused = 0, moved = 0;
		double far = 0, worst = 0, all = 0, heights = 0;
		List<Site.Spot> spots = new ArrayList<>();
		for (int ring = 0; drawn < many && ring < 200; ring++) for (int i = -ring; i <= ring; i++) for (int j = -ring; j <= ring; j++) {
			if (Math.max(Math.abs(i), Math.abs(j)) != ring || drawn == many) continue;
			ChunkPos chunk = spread.getPotentialStructureChunk(seed, i * spread.spacing(), j * spread.spacing());
			int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
			// The game asks no more than that of the spot itself.
			if (!wanted.contains(biome(x, (int) land.about(x, z), z).getRegisteredName()) || !wanted.contains(biome(x, land.top(x, z), z).getRegisteredName())) continue;
			drawn++;
			long asked0 = asks, began = System.nanoTime();
			Site.Spot spot = Site.find(asked.place, land, Site.Room.of(chunk, spread.spacing(), spread.separation()), seed, x, z);
			double ms = (System.nanoTime() - began) / 1e6;
			all += ms;
			heights += asks - asked0;
			worst = Math.max(worst, ms);
			if (spot == null) {
				refused++;
				continue;
			}
			spots.add(spot);
			double away = Math.hypot(spot.x() - x, spot.z() - z);
			if (away > 0) moved++;
			far += away;
		}
		return new Answer(asked.name, drawn, refused, moved, far / Math.max(1, spots.size()), heights / Math.max(1, drawn), all / Math.max(1, drawn), worst, spots);
	}

	/** The whole land around a spot, as the place will know it: counted from its middle. */
	public Ground ground(Site.Spot spot, boolean wet) {
		Site.Land land = land(Set.of());
		Ground whole = Ground.measure((dx, dz) -> wet ? land.floor(spot.x() + dx, spot.z() + dz) : land.top(spot.x() + dx, spot.z() + dz), Ground.Cover.GRASS);
		int base = wet ? Math.max(whole.mended().level(12), land.sea()) : whole.mended().level(12);
		return new Ground(java.util.Arrays.stream(whole.heights()).map(high -> high - base).toArray(), whole.cover());
	}
}
