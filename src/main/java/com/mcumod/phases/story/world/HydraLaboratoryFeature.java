package com.mcumod.phases.story.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * A shed over a shaft, and everything else under it: the hall where weapons are filled with the Tesseract's energy, cells on one
 * side, the coils of the reactor on the other.
 */
public record HydraLaboratoryFeature() implements Feature {

	public static final MapCodec<HydraLaboratoryFeature> CODEC = MapCodec.unit(new HydraLaboratoryFeature());
	private static final int FLOOR = -13, CEILING = -6, WIDE = 13, NORTH = -4, SOUTH = 13;

	@Override
	public MapCodec<HydraLaboratoryFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		Block grey = Works.concrete(DyeColor.GRAY), pale = Works.concrete(DyeColor.LIGHT_GRAY), black = Works.concrete(DyeColor.BLACK), red = Works.concrete(DyeColor.RED);
		Block glow = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE);
		BlockState soil = level.getBlockState(origin.below());
		// The shed.
		w.ground(4, 6, Blocks.COARSE_DIRT, Blocks.STONE);
		w.room(-3, -1, -4, 3, 3, 2, Blocks.STONE_BRICKS, Blocks.POLISHED_DEEPSLATE, black);
		w.fill(0, 0, 2, 0, 1, 2, Blocks.AIR);
		for (int side = -3; side <= 3; side += 6) w.put(side, 1, -1, Blocks.IRON_BARS);
		w.put(0, 3, 0, Blocks.SEA_LANTERN);
		w.put(-2, 0, 1, Blocks.BARREL);
		w.put(2, 0, 1, Blocks.COBWEB);
		// Under it.
		w.room(-WIDE, FLOOR, NORTH, WIDE, CEILING, SOUTH, grey, Blocks.POLISHED_DEEPSLATE, grey);
		for (int x = -WIDE; x <= WIDE; x++) for (int z = NORTH; z <= SOUTH; z++) if (Math.abs(x) == WIDE || z == NORTH || z == SOUTH) w.put(x, FLOOR + 3, z, red);
		w.fill(-2, FLOOR, NORTH + 1, 2, FLOOR, SOUTH - 1, pale);
		// Before the shaft, which goes through it.
		w.bury(-WIDE, NORTH, WIDE, SOUTH, CEILING + 1, soil.isSolidRender() ? soil : Blocks.GRASS_BLOCK.defaultBlockState());
		// The shaft: walls down to the ceiling, then a ladder on the north wall.
		w.fill(-1, CEILING, -4, 1, -1, -2, grey);
		w.fill(0, CEILING, -3, 0, -1, -3, Blocks.AIR);
		w.ladder(0, FLOOR + 1, 0, -3, Direction.SOUTH);
		// Two walls with wide doors.
		for (int side = -1; side <= 1; side += 2) {
			w.fill(side * 5, FLOOR + 1, NORTH + 1, side * 5, CEILING - 1, SOUTH - 1, grey);
			w.fill(side * 5, FLOOR + 3, NORTH + 1, side * 5, FLOOR + 4, SOUTH - 1, Blocks.GLASS);
			w.fill(side * 5, FLOOR + 1, 3, side * 5, FLOOR + 3, 6, Blocks.AIR);
			for (int z = -1; z <= 11; z += 4) {
				w.put(side * 9, CEILING, z, Blocks.SEA_LANTERN);
				w.put(side * 2, CEILING, z, Blocks.SEA_LANTERN);
			}
			// Benches where weapons are put together.
			w.put(side * 4, FLOOR + 1, 0, Blocks.SMITHING_TABLE);
			w.put(side * 4, FLOOR + 1, 1, Blocks.SMOOTH_STONE);
			w.put(side * 4, FLOOR + 2, 1, Blocks.BREWING_STAND);
			w.put(side * 4, FLOOR + 1, 8, Blocks.BLAST_FURNACE);
			w.put(side * 4, FLOOR + 1, 9, Blocks.BARREL);
		}
		// West: glass cylinders with what they made of men, or tried to.
		for (int z = -1; z <= 9; z += 5) {
			w.fill(-11, FLOOR + 1, z, -11, FLOOR + 1, z, Blocks.IRON_BLOCK);
			w.fill(-11, FLOOR + 2, z, -11, FLOOR + 4, z, glow);
			w.put(-11, FLOOR + 5, z, Blocks.SEA_LANTERN);
			w.put(-11, FLOOR + 6, z, Blocks.IRON_BLOCK);
		}
		for (int z = 8; z <= 11; z++) w.put(-6, FLOOR + 1, z, Blocks.BOOKSHELF);
		// East: the coils.
		for (int z = -1; z <= 9; z += 5) {
			w.fill(10, FLOOR + 1, z, 11, CEILING - 1, z + 1, black);
			w.fill(10, FLOOR + 3, z, 11, FLOOR + 3, z + 1, Blocks.SEA_LANTERN);
			w.fill(10, FLOOR + 5, z, 11, FLOOR + 5, z + 1, Blocks.COPPER_BLOCK.waxed().unaffected());
		}
		w.emblem(Works.HYDRA, 0, CEILING - 1, SOUTH, red, black);
		w.fill(-1, FLOOR + 1, SOUTH - 1, 1, FLOOR + 1, SOUTH - 1, Blocks.IRON_BLOCK);
		w.transmitter(Post.HYDRA_LABORATORY);
		w.caches(Post.HYDRA_LABORATORY, Direction.NORTH);
		return true;
	}
}
