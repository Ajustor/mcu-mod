package com.mcumod.phases.phase2.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** Where Bor hid the Aether: a split black pillar bleeding red. The stone inside is bare: bring a containment orb. */
public record DarkMonolithFeature() implements LootRuin {

	public static final MapCodec<DarkMonolithFeature> CODEC = MapCodec.unit(new DarkMonolithFeature());

	@Override
	public MapCodec<DarkMonolithFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		LootRuin.clear(level, origin, 3, 4, Blocks.BLACKSTONE);
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				if (random.nextFloat() < 0.3f) LootRuin.put(level, origin.offset(dx, -1, dz), Blocks.MAGMA_BLOCK);
			}
		}
		int height = 9 + random.nextInt(4);
		for (int side = -1; side <= 1; side += 2) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int y = 0; y < height - Math.abs(dz) * 2 - (side > 0 ? 2 : 0); y++) {
					LootRuin.put(level, origin.offset(side, y, dz), random.nextFloat() < 0.18f ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
				}
			}
		}
		for (int y = 1; y < height - 3; y++) LootRuin.put(level, origin.offset(0, y, -1), Blocks.REDSTONE_BLOCK);
		LootRuin.chest(level, random, origin, Direction.SOUTH, "dark_monolith");
		return true;
	}
}
