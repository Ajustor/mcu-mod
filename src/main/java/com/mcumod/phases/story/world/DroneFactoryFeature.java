package com.mcumod.phases.story.world;

import com.mcumod.phases.ultron.block.ShellBlock;
import com.mcumod.phases.ultron.block.UltronBlocks;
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

/** A forgotten depot, a stair in its shed, and under it the two lines on which Ultron has bodies made for himself. */
public record DroneFactoryFeature() implements Feature {

	public static final MapCodec<DroneFactoryFeature> CODEC = MapCodec.unit(new DroneFactoryFeature());
	private static final int WALL = 13, STAIR_X = -9, STAIR_Z = 9, LINE = 5;

	@Override
	public MapCodec<DroneFactoryFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		w.ground(WALL, 12, Works.concrete(DyeColor.GRAY), Blocks.STONE);
		depot(w);
		hall(w);
		stair(w);
		w.transmitter(Post.DRONE_FACTORY);
		w.caches(Post.DRONE_FACTORY, Direction.SOUTH);
		return true;
	}

	private static void depot(Works w) {
		Block sheet = Works.concrete(DyeColor.LIGHT_GRAY), dark = Blocks.POLISHED_DEEPSLATE, rust = Blocks.CUT_COPPER.waxed().weathered();
		// The yard: worn ground, a painted lane to the shed.
		for (int x = -WALL; x <= WALL; x++) for (int z = -WALL; z <= WALL; z++) {
			int roll = w.random().nextInt(14);
			if (roll < 3) w.put(x, -1, z, roll == 0 ? Blocks.GRAVEL : Blocks.COBBLED_DEEPSLATE);
		}
		for (int x = -4; x <= WALL; x++) if (Math.floorMod(x, 4) < 2) w.put(x, -1, 10, Works.concrete(DyeColor.YELLOW));
		// The shed over the stair, its long side open towards the yard.
		w.room(-WALL, -1, 4, -4, 6, WALL, sheet, dark, dark);
		for (int z = 4; z <= WALL; z++) for (int y = 0; y <= 5; y++) if (z % 3 == 1) w.put(-WALL, y, z, dark);
		for (int x = -WALL; x <= -4; x++) for (int y = 0; y <= 5; y++) if (Math.floorMod(x, 3) == 1) {
			w.put(x, y, 4, dark);
			w.put(x, y, WALL, dark);
		}
		w.fill(-4, 0, 6, -4, 4, 12, Blocks.AIR);
		w.fill(-3, 5, 5, -2, 5, WALL, dark);
		w.put(-4, 5, 9, Blocks.REDSTONE_BLOCK);
		w.put(-5, 5, 7, Blocks.SEA_LANTERN);
		w.put(-5, 5, 11, Blocks.SEA_LANTERN);
		// Containers, some on top of others, and what came out of one.
		container(w, 2, 0, -11, 11, -9, DyeColor.RED);
		container(w, 4, 3, -11, 12, -9, DyeColor.CYAN);
		container(w, 9, 0, -5, 11, 4, DyeColor.ORANGE);
		container(w, -11, 0, -12, -9, -4, DyeColor.GREEN);
		w.fill(-11, 0, -4, -9, 2, -4, Blocks.AIR);
		w.fill(-10, 0, -11, -10, 1, -4, Blocks.AIR);
		shell(w, -10, 0, -8, Direction.SOUTH);
		shell(w, -10, 0, -10, Direction.SOUTH);
		w.fill(-6, 0, -11, -5, 0, -9, Blocks.BARREL);
		w.put(-5, 1, -10, Blocks.BARREL);
		// A mast, with a red light nobody should see from here.
		w.fill(1, 0, -4, 1, 9, -4, Blocks.IRON_BARS);
		w.put(1, 10, -4, Blocks.REDSTONE_BLOCK);
		for (int side = -1; side <= 1; side += 2) w.put(1 + side, 7, -4, Blocks.IRON_BARS);
	}

	private static void container(Works w, int x0, int y0, int z0, int x1, int z1, DyeColor colour) {
		Block paint = Works.concrete(colour), rib = Blocks.DYED_TERRACOTTA.pick(colour);
		boolean along = x1 - x0 > z1 - z0;
		for (int x = x0; x <= x1; x++) for (int y = y0; y <= y0 + 2; y++) for (int z = z0; z <= z1; z++) w.put(x, y, z, Math.floorMod(along ? x : z, 2) == 0 ? paint : rib);
	}

	private static void shell(Works w, int x, int y, int z, Direction facing) {
		w.put(x, y, z, UltronBlocks.SHELL.defaultBlockState().setValue(ShellBlock.FACING, facing));
	}

	private static void hall(Works w) {
		int floor = Post.HALL_FLOOR, ceiling = Post.HALL_CEILING;
		Block wall = Blocks.POLISHED_DEEPSLATE, seam = Blocks.DEEPSLATE_TILES, steel = Works.concrete(DyeColor.LIGHT_GRAY), black = Works.concrete(DyeColor.BLACK), yellow = Works.concrete(DyeColor.YELLOW);
		w.room(-WALL, floor, -WALL, WALL, ceiling, WALL, wall, Works.concrete(DyeColor.GRAY), black);
		for (int i = -WALL; i <= WALL; i++) for (int side = -1; side <= 1; side += 2) {
			for (int y = floor + 1; y < ceiling; y++) if (Math.floorMod(i, 4) == 1) {
				w.put(i, y, side * WALL, seam);
				w.put(side * WALL, y, i, seam);
			}
			Block band = Math.floorMod(i, 4) == 3 ? Blocks.SEA_LANTERN : steel;
			w.put(i, floor + 6, side * WALL, band);
			w.put(side * WALL, floor + 6, i, band);
		}
		// White light in rows over the aisle, red at the far end.
		for (int z = -6; z <= 10; z += 4) for (int x = -1; x <= 1; x++) w.put(x, ceiling, z, x == 0 ? Blocks.SEA_LANTERN : steel);
		for (int side = -1; side <= 1; side += 2) line(w, side * LINE, side < 0 ? 4 : 9, yellow);
		assembler(w, steel, black);
		// Benches along the east wall, with what is still to be fitted.
		for (int z = -6; z <= 7; z++) w.put(12, floor + 1, z, Math.floorMod(z, 5) == 0 ? Blocks.SMITHING_TABLE : Blocks.SMOOTH_STONE);
		w.put(12, floor + 2, -3, Blocks.IRON_BLOCK);
		w.put(12, floor + 2, 3, Blocks.LANTERN);
		w.put(12, floor + 2, 6, Blocks.IRON_BLOCK);
		// The desk of the terminal.
		w.fill(8, floor + 1, -12, 10, floor + 1, -12, black);
		w.fill(8, floor + 2, -12, 10, floor + 3, -12, Blocks.STAINED_GLASS.pick(DyeColor.RED));
		w.put(9, ceiling, -10, Blocks.SEA_LANTERN);
		w.put(-10, ceiling, -10, Blocks.SEA_LANTERN);
		w.put(10, ceiling, 6, Blocks.SEA_LANTERN);
	}

	/** A belt at knee height, and a body on its hook every third step. One can cross it at both ends. */
	private static void line(Works w, int x, int end, Block edge) {
		int floor = Post.HALL_FLOOR, ceiling = Post.HALL_CEILING;
		for (int z = -9; z <= end; z++) {
			w.put(x, floor, z, edge);
			w.put(x, ceiling - 1, z, Blocks.IRON_BLOCK);
			if (z < -7 || z > end - 1) continue;
			w.put(x, floor + 1, z, Blocks.SMOOTH_BASALT);
			if (Math.floorMod(z, 6) == 3) w.put(x - Integer.signum(x), floor, z, Blocks.SEA_LANTERN); // lit from below, from the aisle
			if (Math.floorMod(z, 3) != 0) continue;
			shell(w, x, floor + 2, z, x < 0 ? Direction.EAST : Direction.WEST);
			for (int y = floor + 4; y < ceiling - 1; y++) w.put(x, y, z, Blocks.IRON_CHAIN);
		}
	}

	/** Presses on both sides, pipes up to the ceiling, and the machine in the middle of it. */
	private static void assembler(Works w, Block steel, Block black) {
		int floor = Post.HALL_FLOOR, ceiling = Post.HALL_CEILING;
		w.fill(-3, floor + 1, -12, 3, ceiling - 1, -11, black);
		for (int side = -1; side <= 1; side += 2) {
			w.fill(side * 2, floor + 1, -10, side * 2, floor + 4, -9, steel);
			w.fill(side * 3, floor + 1, -10, side * 3, ceiling - 1, -10, Blocks.CUT_COPPER.waxed().weathered());
			for (int y = floor + 2; y < ceiling; y += 2) w.put(side * 2, y, -11, Blocks.REDSTONE_BLOCK);
		}
		w.fill(-2, floor + 5, -10, 2, floor + 5, -9, Blocks.IRON_BLOCK);
		w.fill(-1, floor + 3, -11, 1, floor + 3, -11, Blocks.STAINED_GLASS.pick(DyeColor.RED));
		w.fill(-1, floor, -8, 1, floor, -6, Works.concrete(DyeColor.YELLOW));
		w.put(0, floor, -7, black);
		w.put(0, floor + 1, -9, UltronBlocks.ASSEMBLER);
	}

	private static void stair(Works w) {
		int bottom = Post.HALL_FLOOR + 1;
		w.fill(STAIR_X - 3, bottom, STAIR_Z - 3, STAIR_X + 3, 3, STAIR_Z + 3, Blocks.POLISHED_DEEPSLATE);
		w.spiral(STAIR_X, STAIR_Z, bottom, Blocks.SMOOTH_STONE, Blocks.POLISHED_ANDESITE_STAIRS);
		w.put(STAIR_X, 3, STAIR_Z, Blocks.SEA_LANTERN);
		for (int y = bottom + 2; y <= 2; y += 4) for (Direction side : Direction.Plane.HORIZONTAL) w.put(STAIR_X + side.getStepX(), y, STAIR_Z + side.getStepZ(), Blocks.SEA_LANTERN);
		w.fill(STAIR_X + 3, 0, STAIR_Z + 1, STAIR_X + 3, 2, STAIR_Z + 2, Blocks.AIR);
		w.fill(STAIR_X + 3, bottom, STAIR_Z - 2, STAIR_X + 3, bottom + 2, STAIR_Z - 1, Blocks.AIR);
	}
}
