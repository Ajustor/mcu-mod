package com.mcumod.phases.story.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * The stronghold of the Red Skull: walls and towers around a yard, a keep at the back, and a stair in the south-west corner down
 * to the hall where he sits, with pillars to stand behind.
 */
public record HydraFortressFeature() implements Feature {

	public static final MapCodec<HydraFortressFeature> CODEC = MapCodec.unit(new HydraFortressFeature());
	private static final int WALL = 14, STAIR_X = -9, STAIR_Z = 9;

	@Override
	public MapCodec<HydraFortressFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		w.ground(WALL, 14, Blocks.COBBLED_DEEPSLATE, Blocks.STONE);
		walls(w);
		keep(w);
		hall(w);
		stair(w);
		w.transmitter(Post.HYDRA_FORTRESS);
		w.caches(Post.HYDRA_FORTRESS, Direction.SOUTH);
		return true;
	}

	private static void walls(Works w) {
		Block brick = Blocks.DEEPSLATE_BRICKS, black = Works.concrete(DyeColor.BLACK), red = Works.concrete(DyeColor.RED);
		for (int i = -WALL; i <= WALL; i++) for (int side = -1; side <= 1; side += 2) {
			// Two thick: one walks on the inner half, behind the battlements.
			for (int y = 0; y < 6; y++) {
				w.put(side * WALL, y, i, brick);
				w.put(side * (WALL - 1), y, Math.max(1 - WALL, Math.min(WALL - 1, i)), y == 5 ? Blocks.POLISHED_DEEPSLATE : brick);
				w.put(i, y, side * WALL, brick);
				w.put(Math.max(1 - WALL, Math.min(WALL - 1, i)), y, side * (WALL - 1), y == 5 ? Blocks.POLISHED_DEEPSLATE : brick);
			}
			w.put(side * WALL, 6, i, brick);
			w.put(i, 6, side * WALL, brick);
			if ((i & 1) == 0) {
				w.put(side * WALL, 7, i, brick);
				w.put(i, 7, side * WALL, brick);
			}
		}
		for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
			int cx = x * (WALL - 1), cz = z * (WALL - 1);
			w.fill(cx - 1, 0, cz - 1, cx + 1, 10, cz + 1, brick);
			w.fill(cx - 1, 11, cz - 1, cx + 1, 11, cz + 1, black);
			w.put(cx, 12, cz, Blocks.LANTERN);
		}
		// The gate, and the banner of the house on both sides.
		w.fill(-2, 0, WALL - 1, 2, 3, WALL, Blocks.AIR);
		w.fill(-2, 4, WALL, 2, 4, WALL, black);
		for (int side = -1; side <= 1; side += 2) {
			w.fill(side * 4, 1, WALL, side * 4, 4, WALL, red);
			w.fill(side * 6, 1, WALL, side * 6, 4, WALL, red);
			// The way up to the walls.
			w.ladder(side * 11, 0, 5, WALL - 2, Direction.NORTH);
		}
		for (int side = -1; side <= 1; side += 2) for (int z = -2; z <= 8; z += 5) {
			w.fill(side * 9, 0, z, side * 9, 1, z, Blocks.POLISHED_DEEPSLATE);
			w.put(side * 9, 2, z, Blocks.LANTERN);
		}
		// Crates in the yard.
		w.fill(6, 0, 7, 7, 0, 8, Blocks.BARREL);
		w.put(7, 1, 8, Blocks.BARREL);
		w.fill(-3, 0, 5, -2, 0, 5, Blocks.PACKED_MUD);
		w.fill(2, 0, 5, 3, 0, 5, Blocks.PACKED_MUD);
	}

	private static void keep(Works w) {
		Block grey = Works.concrete(DyeColor.GRAY), black = Works.concrete(DyeColor.BLACK), red = Works.concrete(DyeColor.RED);
		w.room(-8, -1, -13, 8, 9, -4, grey, Blocks.POLISHED_DEEPSLATE, black);
		w.fill(-1, 0, -4, 1, 2, -4, Blocks.AIR);
		w.emblem(Works.HYDRA, 0, 8, -4, red, black);
		for (int side = -1; side <= 1; side += 2) {
			w.fill(side * 6, 2, -4, side * 6, 4, -4, Blocks.IRON_BARS);
			w.fill(side * 4, 0, -9, side * 4, 8, -9, Blocks.DEEPSLATE_BRICKS);
			w.put(side * 4, 9, -7, Blocks.SEA_LANTERN);
			w.put(side * 7, 0, -8, Blocks.SMITHING_TABLE);
			w.put(side * 7, 0, -6, Blocks.BLAST_FURNACE);
			w.fill(side * 9, 9, -13, side * 9, 9, -4, black);
		}
		w.put(0, 9, -9, Blocks.SEA_LANTERN);
		w.fill(-1, 0, -12, 1, 0, -12, Blocks.IRON_BLOCK);
		for (int x = -8; x <= 8; x += 2) for (int z = -13; z <= -4; z += 9) w.put(x, 10, z, black);
	}

	private static void hall(Works w) {
		int floor = Post.HALL_FLOOR, ceiling = Post.HALL_CEILING, wide = Post.HALL_WIDE + 1;
		Block brick = Blocks.DEEPSLATE_BRICKS, black = Works.concrete(DyeColor.BLACK), red = Works.concrete(DyeColor.RED);
		w.room(-wide, floor, -wide, wide, ceiling, wide, brick, Blocks.POLISHED_DEEPSLATE, brick);
		for (int x = -wide; x <= wide; x++) for (int z = -wide; z <= wide; z++) if (Math.abs(x) == wide || Math.abs(z) == wide) w.put(x, floor + 4, z, red);
		// A red way to the throne.
		w.fill(-1, floor, -8, 1, floor, 11, red);
		for (int side = -1; side <= 1; side += 2) for (int z = -6; z <= 6; z += 6) {
			if (side < 0 && z == 6) continue; // the stairs come out there
			w.fill(side * 6, floor + 1, z, side * 6 + 1, ceiling - 1, z + 1, black);
			w.put(side * 6 + (side < 0 ? 1 : 0), floor + 4, z, Blocks.SEA_LANTERN);
			w.put(side * 6 + (side < 0 ? 0 : 1), floor + 4, z + 1, Blocks.SEA_LANTERN);
		}
		for (int x = -9; x <= 9; x += 6) for (int z = -9; z <= 9; z += 6) if (x != -9 || z != 9) w.put(x, ceiling, z, Blocks.SEA_LANTERN);
		w.fill(-3, floor + 1, -12, 3, floor + 1, -8, black);
		for (int x = -3; x <= 3; x++) w.put(x, floor + 1, -7, Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		w.fill(-1, floor + 2, -12, 1, floor + 3, -12, brick);
		w.put(0, floor + 2, -11, Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		w.emblem(Works.HYDRA, 0, ceiling - 1, -wide, red, black);
	}

	private static void stair(Works w) {
		int bottom = Post.HALL_FLOOR + 1;
		w.fill(STAIR_X - 3, bottom, STAIR_Z - 3, STAIR_X + 3, 3, STAIR_Z + 3, Blocks.DEEPSLATE_BRICKS);
		w.spiral(STAIR_X, STAIR_Z, bottom, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_BRICK_STAIRS);
		w.fill(STAIR_X - 3, 4, STAIR_Z - 3, STAIR_X + 3, 4, STAIR_Z + 3, Works.concrete(DyeColor.BLACK));
		w.put(STAIR_X, 3, STAIR_Z, Blocks.SEA_LANTERN);
		for (int y = bottom + 2; y <= 2; y += 4) for (Direction side : Direction.Plane.HORIZONTAL) w.put(STAIR_X + side.getStepX(), y, STAIR_Z + side.getStepZ(), Blocks.SEA_LANTERN);
		// From the yard at the top, into the hall at the bottom.
		w.fill(STAIR_X + 3, 0, STAIR_Z + 1, STAIR_X + 3, 2, STAIR_Z + 2, Blocks.AIR);
		w.fill(STAIR_X + 3, bottom, STAIR_Z - 2, STAIR_X + 3, bottom + 2, STAIR_Z - 1, Blocks.AIR);
	}
}
