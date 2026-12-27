package com.mcumod.phases.story.world;

import com.mcumod.phases.phase2.world.LootRuin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** What the bases of the story are drawn with, from an origin on the ground. */
record Works(WorldGenLevel level, RandomSource random, BlockPos origin) {

	/** The many heads of HYDRA, and the eagle of S.H.I.E.L.D. */
	static final String[] HYDRA = {
			".#####.",
			".#.#.#.",
			"..###..",
			"#.###.#",
			".#.#.#."};
	static final String[] EAGLE = {
			"#.....#",
			"###.###",
			".#####.",
			"..###..",
			"...#..."};

	static Block concrete(DyeColor colour) {
		return Blocks.CONCRETE.pick(colour);
	}

	void put(int x, int y, int z, Block block) {
		LootRuin.put(level, origin.offset(x, y, z), block);
	}

	void put(int x, int y, int z, BlockState state) {
		level.setBlock(origin.offset(x, y, z), state, 2);
	}

	void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
		for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) put(x, y, z, block);
	}

	/** A box, empty inside. */
	void room(int x0, int y0, int z0, int x1, int y1, int z1, Block wall, Block floor, Block ceiling) {
		for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
			boolean side = x == x0 || x == x1 || z == z0 || z == z1;
			put(x, y, z, side ? wall : y == y0 ? floor : y == y1 ? ceiling : Blocks.AIR);
		}
	}

	/** Flat ground of that size with nothing above, standing on whatever is under it, however far down within reason. */
	void ground(int radius, int height, Block top, Block fill) {
		for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
			for (int y = 0; y < height; y++) put(x, y, z, Blocks.AIR);
			put(x, -1, z, top);
			for (int y = -2; y >= -12; y--) {
				BlockPos at = origin.offset(x, y, z);
				if (y < -3 && level.getBlockState(at).isSolidRender()) break;
				LootRuin.put(level, at, fill);
			}
		}
	}

	/** Earth over a cellar whose roof or walls the slope would leave bare: a layer on top, and a bank around it. */
	void bury(int x0, int z0, int x1, int z1, int top, BlockState soil) {
		int bank = 4;
		BlockState under = soil.is(Blocks.GRASS_BLOCK) ? Blocks.DIRT.defaultBlockState() : soil;
		for (int x = x0 - bank; x <= x1 + bank; x++) for (int z = z0 - bank; z <= z1 + bank; z++) {
			int away = Math.max(Math.max(x0 - x, x - x1), Math.max(Math.max(z0 - z, z - z1), 0));
			for (int y = top - away * 2 + (away > 0 ? 1 : 0); y >= top - 14; y--) {
				if (level.getBlockState(origin.offset(x, y, z)).isSolidRender()) break;
				put(x, y, z, y == top - away * 2 + (away > 0 ? 1 : 0) ? soil : under);
			}
		}
	}

	/** Seven wide, five high, its top row at that height, on a wall that faces north or south. */
	void emblem(String[] drawing, int x, int top, int z, Block on, Block off) {
		for (int row = 0; row < drawing.length; row++) for (int i = 0; i < 7; i++) {
			put(x + i - 3, top - row, z, drawing[row].charAt(i) == '#' ? on : off);
		}
	}

	void ladder(int x, int from, int to, int z, Direction facing) {
		for (int y = from; y <= to; y++) put(x, y, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
	}

	/**
	 * Stairs around a pillar in a shaft of five by five, from the ground down. One comes in by the south end of the east side, and
	 * out by its north end.
	 */
	void spiral(int x, int z, int bottom, Block solid, Block stairs) {
		fill(x - 2, bottom, z - 2, x + 2, 3, z + 2, Blocks.AIR);
		fill(x - 1, bottom, z - 1, x + 1, 2, z + 1, solid);
		fill(x + 2, -1, z + 1, x + 2, -1, z + 2, solid);
		int[][] ring = {{2, 0}, {2, -1}, {2, -2}, {1, -2}, {0, -2}, {-1, -2}, {-2, -2}, {-2, -1}, {-2, 0}, {-2, 1}, {-2, 2}, {-1, 2}, {0, 2}, {1, 2}, {2, 2}, {2, 1}};
		for (int step = 0, y = -1; y >= bottom; step++) {
			int[] at = ring[step % ring.length], next = ring[(step + 1) % ring.length];
			// A landing in each corner, level with the stair after it.
			if (Math.abs(at[0]) == 2 && Math.abs(at[1]) == 2) {
				put(x + at[0], y, z + at[1], solid);
				continue;
			}
			Direction up = Direction.getApproximateNearest(at[0] - next[0], 0, at[1] - next[1]);
			put(x + at[0], y--, z + at[1], stairs.defaultBlockState().setValue(StairBlock.FACING, up));
		}
	}

	void transmitter(Post post) {
		put(post.at.getX(), post.at.getY(), post.at.getZ(), StoryBlocks.TRANSMITTER.defaultBlockState().setValue(TransmitterBlock.POST, post));
	}

	void caches(Post post, Direction facing) {
		for (Post.Cache cache : post.caches) LootRuin.chest(level, random, origin.offset(cache.at()), facing, cache.table());
	}
}
