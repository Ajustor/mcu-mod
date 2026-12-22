package com.mcumod.phases.phase1.world;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Ruined northern chapel (Tønsberg): broken walls, a stone tomb, and the Tesseract resting on it. */
public record TesseractShrineFeature() implements Feature {

	public static final MapCodec<TesseractShrineFeature> CODEC = MapCodec.unit(new TesseractShrineFeature());
	private static final int HALF_X = 4;
	private static final int HALF_Z = 6;

	@Override
	public MapCodec<TesseractShrineFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		for (int dx = -HALF_X; dx <= HALF_X; dx++) {
			for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
				for (int y = -4; y < 0; y++) put(level, origin.offset(dx, y, dz), brick(random));
				for (int y = 0; y < 8; y++) put(level, origin.offset(dx, y, dz), Blocks.AIR);
				boolean wall = Math.abs(dx) == HALF_X || Math.abs(dz) == HALF_Z;
				if (!wall) continue;
				boolean door = dz == HALF_Z && Math.abs(dx) <= 1;
				boolean window = Math.abs(dx) == HALF_X && Math.floorMod(dz, 3) == 0;
				int height = Math.abs(dx) == HALF_X && Math.abs(dz) == HALF_Z ? 6 : 3 + random.nextInt(3);
				for (int y = 0; y < height; y++) {
					if (door && y < 3 || window && (y == 1 || y == 2)) continue;
					put(level, origin.offset(dx, y, dz), brick(random));
				}
			}
		}
		// The tomb of the last guardian.
		for (int dz = -4; dz <= -2; dz++) put(level, origin.offset(0, 0, dz), Blocks.CHISELED_STONE_BRICKS);
		put(level, origin.offset(0, 1, -3), Phase1Blocks.TESSERACT);
		put(level, origin.offset(-2, 0, -4), Blocks.SOUL_LANTERN);
		put(level, origin.offset(2, 0, -4), Blocks.SOUL_LANTERN);
		return true;
	}

	private static void put(WorldGenLevel level, BlockPos pos, Block block) {
		BlockState state = block.defaultBlockState();
		level.setBlock(pos, state, 2);
	}

	private static Block brick(RandomSource random) {
		float roll = random.nextFloat();
		return roll < 0.25f ? Blocks.CRACKED_STONE_BRICKS : roll < 0.55f ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
	}
}
