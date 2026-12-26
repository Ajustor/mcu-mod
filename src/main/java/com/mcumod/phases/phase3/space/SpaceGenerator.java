package com.mcumod.phases.phase3.space;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mcumod.phases.phase3.space.AsteroidPlan.Mat;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import java.util.List;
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

/** Nothing at all, but for the asteroids of {@link AsteroidPlan}. */
public final class SpaceGenerator extends FlatLevelSource {

	public static final MapCodec<SpaceGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(FlatLevelSource::settings)).apply(i, SpaceGenerator::new));

	private SpaceGenerator(FlatLevelGeneratorSettings settings) {
		super(settings);
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	private static BlockState state(Mat mat) {
		return switch (mat) {
			case AIR -> Blocks.AIR.defaultBlockState();
			case ROCK -> SpaceBlocks.ROCK.defaultBlockState();
			case CRUST -> SpaceBlocks.CRUST.defaultBlockState();
			case ICE -> Blocks.PACKED_ICE.defaultBlockState();
			case PALLADIUM -> SpaceBlocks.PALLADIUM_ORE.defaultBlockState();
			case VIBRANIUM -> SpaceBlocks.VIBRANIUM_ORE.defaultBlockState();
			case DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
			case URU -> Phase1Blocks.URU_ORE.defaultBlockState();
		};
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structures,
			BiomeManager biomes, WorldGenRegion region, Set<Holder<Biome>> possible) {
		ChunkPos pos = chunk.getPos();
		int x0 = pos.getMinBlockX(), z0 = pos.getMinBlockZ();
		List<AsteroidPlan.Rock> rocks = AsteroidPlan.rocks(x0, z0, x0 + 15, z0 + 15);
		if (rocks.isEmpty()) return CompletableFuture.completedFuture(chunk); // nearly always
		for (AsteroidPlan.Rock rock : rocks) {
			for (int x = Math.max(x0, (int) Math.floor(rock.x() - rock.radius())); x <= Math.min(x0 + 15, rock.x() + rock.radius()); x++) {
				for (int z = Math.max(z0, (int) Math.floor(rock.z() - rock.radius())); z <= Math.min(z0 + 15, rock.z() + rock.radius()); z++) {
					double dx = x - rock.x(), dz = z - rock.z(), high = Math.sqrt(Math.max(0, rock.radius() * rock.radius() - dx * dx - dz * dz));
					for (int y = (int) Math.floor(rock.y() - high); y <= rock.y() + high; y++) {
						Mat mat = rock.at(x, y, z);
						if (mat != Mat.AIR) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state(mat), false);
					}
				}
			}
		}
		for (var section : chunk.getSections()) section.recalcBlockCounts(); // Lithium keeps its own, see MirrorGenerator
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
		return level.getMinY();
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
		return new NoiseColumn(level.getMinY(), new BlockState[0]);
	}
}
