package com.mcumod.phases.phase1.world;

import com.mcumod.phases.phase1.block.Phase1Blocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/** A scorched bowl with a raised rim, and Mjolnir stuck in a rock at the bottom. */
public record MjolnirCraterFeature() implements Feature {

	public static final MapCodec<MjolnirCraterFeature> CODEC = MapCodec.unit(new MjolnirCraterFeature());
	private static final int RADIUS = 8;
	private static final int DEPTH = 4;

	@Override
	public MapCodec<MjolnirCraterFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int dx = -RADIUS - 2; dx <= RADIUS + 2; dx++) {
			for (int dz = -RADIUS - 2; dz <= RADIUS + 2; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz) + random.nextDouble() * 0.7;
				if (d > RADIUS + 2) continue;
				double floor = d <= RADIUS ? -DEPTH * (1 - (d * d) / (RADIUS * RADIUS)) : 1.4 * (1 - (d - RADIUS) / 2);
				int top = (int) Math.round(floor);
				for (int y = 12; y > top; y--) level.setBlock(origin.offset(dx, y, dz), air, 2);
				for (int y = top; y > top - 3; y--) level.setBlock(origin.offset(dx, y, dz), ground(random, d), 2);
			}
		}
		level.setBlock(origin.offset(0, -DEPTH, 0), Blocks.STONE.defaultBlockState(), 2);
		level.setBlock(origin.offset(0, -DEPTH + 1, 0), Phase1Blocks.MJOLNIR_ROCK.defaultBlockState(), 2);
		return true;
	}

	private static BlockState ground(RandomSource random, double distance) {
		float roll = random.nextFloat();
		if (distance < 3.5) return (roll < 0.15f ? Blocks.MAGMA_BLOCK : roll < 0.6f ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
		return (roll < 0.3f ? Blocks.BLACKSTONE : roll < 0.65f ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState();
	}
}
