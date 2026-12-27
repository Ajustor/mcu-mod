package com.mcumod.phases.dormammu.dark;

import com.mcumod.phases.dormammu.dark.DarkPlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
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

/** Builds the Dark Dimension after {@link DarkPlan}: the same in every world, chunk by chunk, in any order. */
public final class DarkGenerator extends FlatLevelSource {

	public static final MapCodec<DarkGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, DarkGenerator::new));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Map.of(
				Mat.AIR, Blocks.AIR.defaultBlockState(),
				Mat.STONE, DarkBlocks.STONE.defaultBlockState(),
				Mat.CRUST, DarkBlocks.CRUST.defaultBlockState(),
				Mat.FILAMENT, DarkBlocks.FILAMENT.defaultBlockState(),
				Mat.ORB, DarkBlocks.ORB.defaultBlockState(),
				Mat.EMBER, DarkBlocks.EMBER.defaultBlockState()));
	}

	private DarkGenerator(FlatLevelGeneratorSettings settings) {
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
			DarkPlan.Column column = DarkPlan.column(wx, wz);
			for (int y = DarkPlan.LOWEST; y <= DarkPlan.HIGHEST; y++) {
				Mat mat = column.at(y);
				if (mat != Mat.AIR) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, Palette.OF.get(mat), false);
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		DarkPlan.Column column = DarkPlan.column(x, z);
		for (int y = DarkPlan.HIGHEST; y >= DarkPlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(column.at(y)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[DarkPlan.HIGHEST - DarkPlan.LOWEST + 1];
		DarkPlan.Column column = DarkPlan.column(x, z);
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(column.at(DarkPlan.LOWEST + i));
		return new NoiseColumn(DarkPlan.LOWEST, states);
	}

	@Override
	public int getSeaLevel() {
		return DarkPlan.LOWEST;
	}
}
