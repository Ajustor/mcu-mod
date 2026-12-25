package com.mcumod.phases.phase3.vormir;

import com.mcumod.phases.phase3.vormir.VormirPlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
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

/** Builds Vormir after {@link VormirPlan}: the same in every world, chunk by chunk, in any order. */
public final class VormirGenerator extends FlatLevelSource {

	public static final MapCodec<VormirGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, VormirGenerator::new));

	private static final class Palette {
		static final Map<Mat, BlockState> OF = new EnumMap<>(Mat.class);

		static {
			for (Mat mat : Mat.values()) OF.put(mat, state(mat));
		}

		private static BlockState state(Mat mat) {
			return switch (mat) {
				case AIR -> Blocks.AIR.defaultBlockState();
				case BEDROCK -> Blocks.BEDROCK.defaultBlockState();
				case ROCK -> VormirBlocks.ROCK.defaultBlockState();
				case SAND -> VormirBlocks.SAND.defaultBlockState();
				case WATER -> Blocks.WATER.defaultBlockState();
				case SLAB -> Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState();
				case STEP -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
				case CARVED -> VormirBlocks.CARVED.defaultBlockState();
				case ALTAR -> VormirBlocks.ALTAR.defaultBlockState();
			};
		}
	}

	private VormirGenerator(FlatLevelGeneratorSettings settings) {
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
			VormirPlan.Column column = VormirPlan.column(wx, wz);
			for (int y = VormirPlan.LOWEST; y <= column.top(); y++) {
				Mat mat = column.at(y);
				if (mat != Mat.AIR) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, Palette.OF.get(mat), false);
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	/** The keeper of the stone. */
	@Override
	public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
		BlockPos home = Vormir.KEEPER_POST.pos();
		if (home.getX() >> 4 == chunk.getPos().x() && home.getZ() >> 4 == chunk.getPos().z()) level.addFreshEntityWithPassengers(Vormir.KEEPER_POST.settle(level.getLevel()));
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		VormirPlan.Column column = VormirPlan.column(x, z);
		for (int y = column.top(); y >= VormirPlan.LOWEST; y--) if (type.isOpaque().test(Palette.OF.get(column.at(y)))) return y + 1;
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		BlockState[] states = new BlockState[VormirPlan.HIGHEST - VormirPlan.LOWEST + 1];
		VormirPlan.Column column = VormirPlan.column(x, z);
		for (int i = 0; i < states.length; i++) states[i] = Palette.OF.get(column.at(VormirPlan.LOWEST + i));
		return new NoiseColumn(VormirPlan.LOWEST, states);
	}

	@Override
	public int getSeaLevel() {
		return VormirPlan.WATER;
	}
}
