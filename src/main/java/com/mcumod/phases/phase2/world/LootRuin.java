package com.mcumod.phases.phase2.world;

import com.mcumod.McuMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.levelgen.feature.Feature;

/** Shared tools of the small Phase 2 ruins. */
interface LootRuin extends Feature {

	static void put(WorldGenLevel level, BlockPos pos, Block block) {
		level.setBlock(pos, block.defaultBlockState(), 2);
	}

	/** A chest filled from {@code data/mcu/loot_table/chests/<table>.json} when first opened. */
	static void chest(WorldGenLevel level, RandomSource random, BlockPos pos, Direction facing, String table) {
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
		RandomizableContainer.setBlockEntityLootTable(level, random, pos,
				ResourceKey.create(Registries.LOOT_TABLE, McuMod.id("chests/" + table)));
	}

	/** Solid foundation down to the ground, clear air above. */
	static void clear(WorldGenLevel level, BlockPos origin, int radius, int height, Block base) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				for (int y = -4; y < 0; y++) put(level, origin.offset(dx, y, dz), base);
				for (int y = 0; y < height; y++) put(level, origin.offset(dx, y, dz), Blocks.AIR);
			}
		}
	}
}
