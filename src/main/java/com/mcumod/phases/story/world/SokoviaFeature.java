package com.mcumod.phases.story.world;

import com.mcumod.phases.ultron.block.UltronBlocks;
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
 * The square of Sokovia and its church, open to the sky since the bombs. In the choir, where the altar was, the engine. Breaches
 * on every side: neither those who defend it nor those who come for it have only one door.
 */
public record SokoviaFeature() implements Feature {

	public static final MapCodec<SokoviaFeature> CODEC = MapCodec.unit(new SokoviaFeature());
	private static final int WALL = 15, SIDE = 6, BACK = -15, FRONT = 1, HIGH = 8;

	@Override
	public MapCodec<SokoviaFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		w.ground(WALL, 22, Blocks.COBBLESTONE, Blocks.STONE);
		square(w);
		church(w);
		roof(w);
		tower(w);
		breaches(w);
		inside(w);
		w.transmitter(Post.SOKOVIA);
		w.caches(Post.SOKOVIA, Direction.SOUTH);
		return true;
	}

	private static Block stone(Works w) {
		int roll = w.random().nextInt(12);
		return roll < 2 ? Blocks.CRACKED_STONE_BRICKS : roll == 2 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
	}

	private static void square(Works w) {
		for (int x = -WALL; x <= WALL; x++) for (int z = -WALL; z <= WALL; z++) {
			double away = Math.hypot(x, z - 9);
			int roll = w.random().nextInt(10);
			// Rings of darker setts around the middle of the square, worn towards the edges.
			Block sett = Math.abs(away - 6) < 0.6 || Math.abs(away - 2) < 0.6 ? Blocks.POLISHED_BLACKSTONE : roll < 2 ? Blocks.ANDESITE : roll == 2 ? Blocks.GRAVEL : Blocks.COBBLESTONE;
			if (Math.max(Math.abs(x), Math.abs(z)) > 13 && roll > 5) sett = roll > 7 ? Blocks.COARSE_DIRT : Blocks.GRAVEL;
			w.put(x, -1, z, sett);
		}
		// Cover: what is left of walls and of a cart, never in the way of the door.
		rubble(w, -9, 6, 3);
		rubble(w, 9, 7, 3);
		rubble(w, -7, 13, 2);
		rubble(w, 8, 13, 2);
		w.fill(-13, 0, 6, -11, 0, 9, Blocks.DARK_OAK_PLANKS);
		w.put(-12, 1, 7, Blocks.BARREL);
		w.put(-13, 1, 9, Blocks.BARREL);
		for (int side = -1; side <= 1; side += 2) for (int z = 3; z <= 14; z += 11) {
			w.fill(side * 11, 0, z, side * 11, 3, z, Blocks.IRON_BARS);
			w.put(side * 11, 4, z, z == 3 ? Blocks.LANTERN : Blocks.IRON_BARS);
		}
	}

	private static void rubble(Works w, int x, int z, int wide) {
		for (int i = -wide; i <= wide; i++) for (int j = -1; j <= 1; j++) {
			int high = 2 - Math.abs(j) - (Math.abs(i) == wide ? 1 : 0) - w.random().nextInt(2);
			for (int y = 0; y <= high; y++) w.put(x + i, y, z + j, y == 0 && j != 0 ? Blocks.COBBLESTONE : stone(w));
		}
		w.fill(x - 1, 0, z, x + 1, 1, z, Blocks.STONE_BRICKS);
	}

	private static void church(Works w) {
		Block plaster = Blocks.CALCITE;
		for (int x = -SIDE; x <= SIDE; x++) for (int z = BACK; z <= FRONT; z++) {
			boolean wall = Math.abs(x) == SIDE || z == BACK || z == FRONT;
			w.put(x, -1, z, (x + z & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.SMOOTH_STONE);
			if (!wall) continue;
			boolean pier = Math.abs(x) == SIDE && Math.floorMod(z - BACK, 4) == 0 || Math.abs(x) == SIDE && (z == BACK || z == FRONT);
			for (int y = 0; y < HIGH; y++) w.put(x, y, z, pier || y < 2 || y == HIGH - 1 ? stone(w) : plaster);
		}
		// Tall windows between the piers, half of them blown out.
		for (int side = -1; side <= 1; side += 2) for (int bay = 0; bay < 4; bay++) {
			int z = BACK + 2 + bay * 4;
			DyeColor colour = bay % 2 == 0 ? DyeColor.RED : DyeColor.YELLOW;
			for (int y = 3; y <= 5; y++) w.put(side * SIDE, y, z, w.random().nextInt(3) == 0 ? Blocks.AIR : Blocks.STAINED_GLASS.pick(colour));
		}
		for (int x = -1; x <= 1; x++) for (int y = 3; y <= 6 - Math.abs(x); y++) w.put(x, y, BACK, Blocks.STAINED_GLASS.pick(x == 0 ? DyeColor.YELLOW : DyeColor.BLUE));
	}

	/** Two slopes, with nothing left of them over the choir. */
	private static void roof(Works w) {
		for (int z = BACK; z <= FRONT; z++) for (int x = -SIDE; x <= SIDE; x++) {
			int y = HIGH + SIDE - Math.abs(x);
			boolean gable = z == BACK || z == FRONT;
			if (gable) for (int up = HIGH; up < y; up++) w.put(x, up, z, up > HIGH + 3 ? Blocks.CALCITE : stone(w));
			double hole = Math.hypot(x * 0.9, z - Post.SOKOVIA_CORE.getZ()) + w.random().nextDouble() * 1.6;
			if (hole < 6) continue;
			if (x == 0) w.put(x, y, z, Blocks.DEEPSLATE_TILES);
			else w.put(x, y, z, Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST));
		}
	}

	/** Over the door, under a dome of green copper. */
	private static void tower(Works w) {
		int top = 16;
		Block copper = Blocks.CUT_COPPER.waxed().oxidized();
		for (int x = -3; x <= 3; x++) for (int z = -1; z <= 4; z++) for (int y = 0; y <= top; y++) {
			boolean wall = Math.abs(x) == 3 || z == -1 || z == 4, corner = Math.abs(x) == 3 && (z == -1 || z == 4);
			boolean belfry = y >= 12 && y <= 14 && !corner && (Math.abs(x) <= 1 || z == 1 || z == 2);
			w.put(x, y, z, !wall || belfry ? Blocks.AIR : corner || y % 8 == 0 ? stone(w) : Blocks.CALCITE);
		}
		w.fill(-2, 10, 0, 2, 10, 3, Blocks.DARK_OAK_PLANKS);
		w.put(0, 14, 1, Blocks.IRON_CHAIN);
		w.put(0, 13, 1, Blocks.GOLD_BLOCK);
		for (int y = 0; y <= 5; y++) {
			double wide = new double[]{3.6, 3.9, 3.4, 2.4, 1.2, 0.6}[y];
			for (int x = -4; x <= 4; x++) for (int z = -3; z <= 6; z++) if (Math.hypot(x, z - 1.5) <= wide) w.put(x, top + 1 + y, z, copper);
		}
		w.fill(0, top + 6, 1, 0, top + 9, 1, Blocks.IRON_BARS);
		w.put(1, top + 8, 1, Blocks.IRON_BARS);
		w.put(-1, top + 8, 1, Blocks.IRON_BARS);
		// The way in, straight through the tower and into the nave.
		for (int z = -1; z <= 4; z++) for (int x = -1; x <= 1; x++) for (int y = 0; y <= 4 - Math.abs(x); y++) w.put(x, y, z, Blocks.AIR);
	}

	private static void breaches(Works w) {
		for (int side = -1; side <= 1; side += 2) for (int z = -11; z <= -5; z++) {
			int high = 4 - Math.abs(z + 8);
			for (int y = 0; y <= high; y++) w.put(side * SIDE, y, z, Blocks.AIR);
			if (Math.abs(z + 8) > 2) w.put(side * (SIDE + 1), 0, z, Blocks.COBBLESTONE);
		}
		for (int i = 0; i < 26; i++) {
			int x = w.random().nextInt(27) - 13, z = w.random().nextInt(16) - 14;
			if (Math.abs(x) > SIDE + 2) w.put(x, 0, z, w.random().nextBoolean() ? Blocks.COBBLESTONE : Blocks.CRACKED_STONE_BRICKS);
		}
	}

	private static void inside(Works w) {
		BlockPos core = Post.SOKOVIA_CORE;
		int x0 = core.getX(), z0 = core.getZ();
		// Benches, those of one side pushed over.
		for (int z = -4; z <= -2; z += 2) for (int side = -1; side <= 1; side += 2) for (int x = 3; x <= 4; x++) {
			w.put(side * x, 0, z, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		}
		// The floor was opened for it: dark metal, and cables to the walls.
		for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
			double away = Math.hypot(x, z);
			if (away < 3.4) w.put(x0 + x, -1, z0 + z, away < 1.8 ? Blocks.NETHERITE_BLOCK : Blocks.POLISHED_BLACKSTONE);
		}
		for (int x = 4; x <= 5; x++) for (int side = -1; side <= 1; side += 2) w.put(side * x, -1, z0, Blocks.NETHERITE_BLOCK);
		w.put(x0, 0, z0, Blocks.NETHERITE_BLOCK);
		w.put(x0, core.getY(), z0, UltronBlocks.CORE);
		w.put(-5, 0, -2, Blocks.LANTERN);
		w.put(5, 0, -14, Blocks.LANTERN);
		w.put(-5, 0, -14, Blocks.LANTERN);
	}
}
