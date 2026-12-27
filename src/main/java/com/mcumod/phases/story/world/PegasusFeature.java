package com.mcumod.phases.story.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * Where S.H.I.E.L.D. studied the Tesseract, after what it did: the east side of the hall is down, a stair in the south-west
 * corner still leads to the laboratory, and there the ring that held the cube is burnt and empty.
 */
public record PegasusFeature() implements Feature {

	public static final MapCodec<PegasusFeature> CODEC = MapCodec.unit(new PegasusFeature());
	private static final int WALL = 13, HIGH = 7, STAIR_X = -9, STAIR_Z = 9;

	@Override
	public MapCodec<PegasusFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		w.ground(WALL, 12, Works.concrete(DyeColor.LIGHT_GRAY), Blocks.STONE);
		hall(w);
		laboratory(w);
		stair(w);
		w.transmitter(Post.PEGASUS);
		w.caches(Post.PEGASUS, Direction.SOUTH);
		return true;
	}

	private static void hall(Works w) {
		Block white = Works.concrete(DyeColor.WHITE), grey = Works.concrete(DyeColor.GRAY), pale = Works.concrete(DyeColor.LIGHT_GRAY), navy = Works.concrete(DyeColor.BLUE);
		w.room(-WALL, -1, -WALL, WALL, HIGH, WALL, white, pale, grey);
		for (int i = -10; i <= 10; i++) if (i % 5 != 0) for (int y = 2; y <= 4; y++) {
			w.put(i, y, -WALL, Blocks.GLASS);
			if (i > 3) w.put(i, y, WALL, Blocks.GLASS);
			if (i < 5) w.put(-WALL, y, i, Blocks.GLASS);
		}
		w.fill(-WALL, 5, -WALL, WALL, 5, -WALL, grey);
		w.emblem(Works.EAGLE, -5, 6, -WALL + 1, navy, white);
		// Pillars, the desk of the entrance, crates.
		for (int x = -5; x <= 1; x += 6) for (int z = -6; z <= 6; z += 12) {
			w.fill(x, 0, z, x, HIGH - 1, z, grey);
			w.put(x, HIGH, z + 1, Blocks.SEA_LANTERN);
		}
		w.fill(-3, 0, 3, 0, 0, 3, Blocks.SMOOTH_QUARTZ);
		w.put(-3, 0, 2, Blocks.CARTOGRAPHY_TABLE);
		w.fill(-12, 0, -12, -11, 0, -10, Blocks.BARREL);
		w.put(-12, 1, -12, Blocks.BARREL);
		w.put(-9, HIGH, -6, Blocks.SEA_LANTERN);
		collapse(w);
		// The way in stays clear, whatever fell.
		w.fill(-2, 0, WALL, 2, 3, WALL, Blocks.AIR);
		w.fill(-2, 4, WALL, 2, 4, WALL, grey);
		w.fill(-2, 0, 5, 2, 4, WALL - 1, Blocks.AIR);
	}

	/** The further east, the less is left standing; what fell lies there. */
	private static void collapse(Works w) {
		Block[] rubble = {Blocks.GRAVEL, Works.concrete(DyeColor.WHITE), Blocks.COBBLESTONE, Works.concrete(DyeColor.GRAY)};
		for (int x = 3; x <= WALL; x++) for (int z = -WALL; z <= WALL; z++) {
			double worn = (x - 2) * 0.75 + w.random().nextDouble() * 2.2 - Math.abs(z) * 0.12;
			int left = (int) Math.round(HIGH - worn);
			for (int y = Math.max(0, left); y <= HIGH; y++) w.put(x, y, z, Blocks.AIR);
			boolean outside = x == WALL || Math.abs(z) == WALL;
			if (!outside && w.random().nextInt(9) < x - 3) {
				int high = w.random().nextInt(x > 9 ? 3 : 2);
				for (int y = 0; y <= high; y++) w.put(x, y, z, rubble[w.random().nextInt(rubble.length)]);
			}
		}
		// What is left of the roof, bent bars, and a floor burnt from below.
		for (int i = 0; i < 9; i++) w.fill(4 + i, 0, -8 + i / 2, 4 + i, 1 + i % 3, -8 + i / 2, Blocks.IRON_BARS);
		for (int x = 5; x <= 10; x++) for (int z = -3; z <= 3; z++) if (Math.hypot(x - 7.5, z) < 3) {
			w.fill(x, 0, z, x, 3, z, Blocks.AIR);
			w.put(x, -1, z, Math.hypot(x - 7.5, z) < 1.8 ? Blocks.BLACKSTONE : Blocks.COBBLED_DEEPSLATE);
		}
	}

	private static void laboratory(Works w) {
		int floor = Post.HALL_FLOOR, ceiling = Post.HALL_CEILING;
		Block white = Works.concrete(DyeColor.WHITE), grey = Works.concrete(DyeColor.GRAY), navy = Works.concrete(DyeColor.BLUE), black = Works.concrete(DyeColor.BLACK);
		w.room(-WALL, floor, -WALL, WALL, ceiling, WALL, white, Works.concrete(DyeColor.LIGHT_GRAY), grey);
		for (int x = -WALL; x <= WALL; x++) for (int z = -WALL; z <= WALL; z++) if (Math.abs(x) == WALL || Math.abs(z) == WALL) w.put(x, floor + 5, z, navy);
		for (int x = -10; x <= 10; x += 5) for (int z = -10; z <= 5; z += 5) if (w.random().nextInt(4) > 0) w.put(x, ceiling, z, Blocks.SEA_LANTERN);
		// The ring that held the cube: burnt all around, and open.
		for (int x = -5; x <= 5; x++) for (int z = -6; z <= 4; z++) {
			double away = Math.hypot(x, z + 1) + w.random().nextDouble() * 1.4;
			if (away < 3) w.put(x, floor, z, Blocks.BLACKSTONE);
			else if (away < 5.6) w.put(x, floor, z, Blocks.COBBLED_DEEPSLATE);
		}
		w.fill(-1, floor + 1, -2, 1, floor + 1, 0, black);
		w.put(0, floor + 2, -1, Blocks.IRON_BARS);
		for (int side = -1; side <= 1; side += 2) {
			w.fill(side * 3, floor + 1, -1, side * 3, floor + 4, -1, Blocks.IRON_BLOCK);
			w.put(side * 2, floor + 5, -1, Blocks.IRON_BLOCK);
			// Cabins of glass, with what they were working on.
			w.fill(side * 8, floor + 1, -8, side * 8, floor + 3, -4, Blocks.GLASS);
			w.put(side * 8, floor + 2, -6, Blocks.AIR);
			w.fill(side * 12, floor + 1, -7, side * 12, floor + 1, -3, Blocks.SMOOTH_QUARTZ);
			w.put(side * 12, floor + 2, -6, Blocks.BREWING_STAND);
			w.put(side * 6, floor + 1, -12, Blocks.CARTOGRAPHY_TABLE);
			w.fill(side * 2, floor + 1, -12, side * 4, floor + 1, -12, Blocks.SMOOTH_QUARTZ);
		}
		w.put(0, floor + 6, -1, Blocks.IRON_BLOCK);
		w.fill(9, floor + 1, 9, 11, floor + 1, 11, Blocks.GRAVEL);
		w.fill(10, floor + 2, 10, 11, floor + 2, 11, Blocks.COBBLESTONE);
		w.emblem(Works.EAGLE, 0, ceiling - 1, -WALL, navy, white);
	}

	private static void stair(Works w) {
		int bottom = Post.HALL_FLOOR + 1;
		Block grey = Works.concrete(DyeColor.GRAY);
		w.fill(STAIR_X - 3, bottom, STAIR_Z - 3, STAIR_X + 3, 3, STAIR_Z + 3, grey);
		w.spiral(STAIR_X, STAIR_Z, bottom, Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE_STAIRS);
		w.fill(STAIR_X - 3, 4, STAIR_Z - 3, STAIR_X + 3, 4, STAIR_Z + 3, grey);
		w.put(STAIR_X, 3, STAIR_Z, Blocks.SEA_LANTERN);
		for (int y = bottom + 2; y <= 2; y += 4) for (Direction side : Direction.Plane.HORIZONTAL) w.put(STAIR_X + side.getStepX(), y, STAIR_Z + side.getStepZ(), Blocks.SEA_LANTERN);
		w.fill(STAIR_X + 3, 0, STAIR_Z + 1, STAIR_X + 3, 2, STAIR_Z + 2, Blocks.AIR);
		w.fill(STAIR_X + 3, bottom, STAIR_Z - 2, STAIR_X + 3, bottom + 2, STAIR_Z - 1, Blocks.AIR);
	}
}
