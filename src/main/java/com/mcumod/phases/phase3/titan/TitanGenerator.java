package com.mcumod.phases.phase3.titan;

import com.mcumod.McuMod;
import com.mcumod.phases.phase3.titan.TitanPlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.loot.LootTable;

/** Builds Titan after {@link TitanPlan}: the same in every world, chunk by chunk, in any order. */
public final class TitanGenerator extends FlatLevelSource {

	public static final MapCodec<TitanGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, TitanGenerator::new));

	private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/titan_wreck"));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case BEDROCK -> Blocks.BEDROCK.defaultBlockState();
				case ROCK -> Blocks.TERRACOTTA.defaultBlockState();
				case SAND -> Blocks.RED_SAND.defaultBlockState();
				case SANDSTONE -> Blocks.RED_SANDSTONE.defaultBlockState();
				case BAND -> dyed(DyeColor.ORANGE);
				case BAND_DARK, TRIM -> dyed(DyeColor.BROWN);
				case RUBBLE, PAVING -> Blocks.MUD_BRICKS.defaultBlockState();
				case WALL, INLAY -> dyed(DyeColor.WHITE);
				case WALL_WORN -> Blocks.PACKED_MUD.defaultBlockState();
				case FLOOR -> Blocks.STRIPPED_SPRUCE_WOOD.defaultBlockState();
				case DARK_INLAY, DECK -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
				case IRON -> Blocks.DEEPSLATE_TILES.defaultBlockState();
				case IRON_WORN -> dyed(DyeColor.GRAY);
				case PADDLE -> Blocks.CUT_COPPER.waxed().exposed().defaultBlockState();
				case AXLE, FRAME -> Blocks.POLISHED_BLACKSTONE.defaultBlockState();
				case MOON -> Blocks.ANDESITE.defaultBlockState();
				case MOON_DARK -> Blocks.TUFF.defaultBlockState();
				case HULL -> Blocks.CUT_COPPER.waxed().oxidized().defaultBlockState();
				case HULL_WORN -> Blocks.CUT_COPPER.waxed().weathered().defaultBlockState();
				case LAMP -> Blocks.SEA_LANTERN.defaultBlockState();
			};
		}

		private static BlockState dyed(DyeColor colour) {
			return Blocks.DYED_TERRACOTTA.pick(colour).defaultBlockState();
		}
	}

	private TitanGenerator(FlatLevelGeneratorSettings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structures,
			BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		ChunkPos pos = chunk.getPos();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			int wx = pos.getBlockX(x), wz = pos.getBlockZ(z);
			TitanPlan.Column column = TitanPlan.column(wx, wz);
			for (int y = TitanPlan.LOWEST; y <= column.top(); y++) {
				Mat mat = column.at(y);
				if (mat != Mat.AIR) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, Palette.OF.get(mat), false);
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	/** What the crew of the wreck left behind. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		for (int[] chest : TitanPlan.Wreck.chests()) {
			if (chest[0] >> 4 != chunk.getPos().x() || chest[2] >> 4 != chunk.getPos().z()) continue;
			BlockPos at = new BlockPos(chest[0], chest[1], chest[2]);
			level.setBlock(at, Blocks.CHEST.defaultBlockState(), 2);
			RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), at, LOOT);
		}
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		TitanPlan.Column column = TitanPlan.column(x, z);
		for (int y = column.top(); y >= TitanPlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(column.at(y)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[TitanPlan.HIGHEST - TitanPlan.LOWEST + 1];
		TitanPlan.Column column = TitanPlan.column(x, z);
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(column.at(TitanPlan.LOWEST + i));
		return new NoiseColumn(TitanPlan.LOWEST, states);
	}
}
