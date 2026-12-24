package com.mcumod.phases.phase2.world;

import com.mcumod.village.McuVillagers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.DyeColor;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;

/** Outpost of Kamar-Taj: a small open temple with a training circle and the relics of a departed master. */
public record SanctumFeature() implements LootRuin {

	public static final MapCodec<SanctumFeature> CODEC = MapCodec.unit(new SanctumFeature());
	private static final int R = 5;
	private static final Block COPPER = Blocks.CUT_COPPER.waxed().weathered();

	@Override
	public MapCodec<SanctumFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		LootRuin.clear(level, origin, R, 9, Blocks.STONE_BRICKS);
		for (int dx = -R; dx <= R; dx++) {
			for (int dz = -R; dz <= R; dz++) {
				int ax = Math.abs(dx), az = Math.abs(dz);
				double d = Math.sqrt(dx * dx + dz * dz);
				LootRuin.put(level, origin.offset(dx, -1, dz), Math.abs(d - 3) < 0.5 ? COPPER : Blocks.DARK_OAK_PLANKS);
				boolean pillar = ax == R && az == R || ax == R && az == 2 || az == R && ax == 2;
				for (int y = 0; pillar && y < 5; y++) LootRuin.put(level, origin.offset(dx, y, dz), Blocks.STRIPPED_DARK_OAK_LOG);
				if (dz == -R && ax < 5 && ax != 2) for (int y = 0; y < 5; y++) {
					LootRuin.put(level, origin.offset(dx, y, dz), y > 0 && y < 4 && ax <= 1 ? Blocks.STAINED_GLASS.pick(DyeColor.ORANGE) : Blocks.DYED_TERRACOTTA.pick(DyeColor.RED));
				}
				// Two-tiered roof.
				LootRuin.put(level, origin.offset(dx, 5, dz), ax == R || az == R ? COPPER : Blocks.DARK_OAK_PLANKS);
				if (ax <= 3 && az <= 3) LootRuin.put(level, origin.offset(dx, 6, dz), COPPER);
				if (ax <= 1 && az <= 1) LootRuin.put(level, origin.offset(dx, 7, dz), COPPER);
			}
		}
		LootRuin.put(level, origin.offset(0, 8, 0), Blocks.LIGHTNING_ROD.waxed().unaffected());
		LootRuin.put(level, origin.offset(0, 4, 0), Blocks.LANTERN);
		LootRuin.put(level, origin.offset(-3, 0, -4), Blocks.BOOKSHELF);
		LootRuin.put(level, origin.offset(3, 0, -4), Blocks.BOOKSHELF);
		LootRuin.put(level, origin.offset(-4, 0, -3), Blocks.BOOKSHELF);
		LootRuin.put(level, origin.offset(4, 0, -3), Blocks.BOOKSHELF);
		LootRuin.chest(level, random, origin.offset(0, 0, -4), Direction.SOUTH, "sanctum");
		LootRuin.put(level, origin.offset(3, 0, -2), McuVillagers.MYSTIC_MASTER.block());
		McuVillagers.settle(level, origin.offset(1, 0, -1), McuVillagers.MYSTIC_MASTER);
		return true;
	}
}
