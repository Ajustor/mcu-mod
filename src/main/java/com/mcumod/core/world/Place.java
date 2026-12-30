package com.mcumod.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A place up to 64 blocks wide, drawn on a {@link Sketch}. Known to the game as a {@link LaidStructure}, each chunk draws its part of it.
 * As a feature, which {@code /place} asks for as well as the ruins a world had already decided before such places existed, it is drawn at
 * once, as far as one may write.
 */
public interface Place extends Feature {

	/** Whether it may stand on that land. Asked before the place is announced, never after. */
	boolean suits(Ground ground);

	/** How far from the middle there may be no water. */
	int dry();

	/** What it digs under the ground of its middle. A world that is not deep enough gets a hill. */
	int depth();

	/** Whether it stands in water as well: its land is then the bottom, its middle no lower than the sea, and what it opens under that fills up. */
	default boolean wet() {
		return false;
	}

	void draw(Sketch sketch);

	static Ground.Cover cover(Holder<Biome> biome) {
		if (biome.is(Biomes.DESERT)) return Ground.Cover.SAND;
		if (biome.is(BiomeTags.IS_BADLANDS)) return Ground.Cover.RED_SAND;
		return biome.value().getBaseTemperature() < 0.15f ? Ground.Cover.SNOW : Ground.Cover.GRASS;
	}

	/** The same for the same place of the same world. */
	static long seed(long world, int x, int z) {
		return Double.doubleToLongBits(new Grain(world).at(x, z)) * 31 + world;
	}

	@Override
	default boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		int x = origin.getX(), z = origin.getZ();
		boolean making = level.getLevel() != level;
		Ground.Heights heights = making
				? (dx, dz) -> generator.getFirstFreeHeight(x + dx, z + dz, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getLevel().getChunkSource().randomState())
				: (dx, dz) -> Stamp.natural(level, x + dx, z + dz) + 1;
		Ground.Cover cover = cover(level.getBiome(origin));
		int base = Math.max(Ground.measure(heights, cover).level(12), Math.max(level.getMinY() + depth() + 3, wet() ? level.getSeaLevel() : level.getMinY()));
		Sketch sketch = new Sketch(Ground.measure((dx, dz) -> heights.at(dx, dz) - base, cover), seed(level.getSeed(), x, z));
		if (wet()) sketch.sea(level.getSeaLevel() - base);
		BoundingBox all = new BoundingBox(x - Sketch.REACH, level.getMinY(), z - Sketch.REACH, x + Sketch.REACH, level.getMaxY(), z + Sketch.REACH);
		ChunkPos here = ChunkPos.containing(origin);
		if (making) sketch.within(16 + Math.min(Math.min(x - here.getMinBlockX(), here.getMaxBlockX() - x), Math.min(z - here.getMinBlockZ(), here.getMaxBlockZ() - z)));
		draw(sketch);
		Stamp.put(sketch, level, new BlockPos(x, base, z), !making ? all : new BoundingBox(Math.max(all.minX(), here.getMinBlockX() - 16), all.minY(), Math.max(all.minZ(), here.getMinBlockZ() - 16),
				Math.min(all.maxX(), here.getMaxBlockX() + 16), all.maxY(), Math.min(all.maxZ(), here.getMaxBlockZ() + 16)));
		return true;
	}
}
