package com.mcumod.phases.phase2.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** Vault of Morag: a drowned-looking ruin around a pit of light, where the Orb waits. */
public record MoragVaultFeature() implements LootRuin {

	public static final MapCodec<MoragVaultFeature> CODEC = MapCodec.unit(new MoragVaultFeature());
	private static final int R = 4;

	@Override
	public MapCodec<MoragVaultFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		LootRuin.clear(level, origin, R, 7, Blocks.PRISMARINE_BRICKS);
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				int ax = Math.abs(dx), az = Math.abs(dz), edge = Math.max(ax, az);
				if (edge == R) {
					boolean door = dz == R && ax <= 1;
					int height = 3 + random.nextInt(3);
					for (int y = 0; y < height; y++) {
						if (door && y < 3) continue;
						LootRuin.put(level, origin.offset(dx, y, dz), wall(random));
					}
				} else if (edge == 2 || edge == 1) {
					LootRuin.put(level, origin.offset(dx, -1, dz), Blocks.CRYING_OBSIDIAN);
				}
			}
		}
		LootRuin.put(level, origin.below(), Blocks.SEA_LANTERN);
		LootRuin.chest(level, random, origin, Direction.SOUTH, "morag_vault");
		return true;
	}

	private static Block wall(RandomSource random) {
		return random.nextFloat() < 0.3f ? Blocks.DARK_PRISMARINE : random.nextFloat() < 0.4f ? Blocks.PRISMARINE : Blocks.PRISMARINE_BRICKS;
	}
}
