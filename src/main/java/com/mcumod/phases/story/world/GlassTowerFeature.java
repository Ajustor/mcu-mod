package com.mcumod.phases.story.world;

import com.mcumod.phases.invasion.InvasionBlocks;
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
 * A tower of glass, eight floors around a staircase, and a terrace wider than itself on top. There stands the machine, open to
 * the sky, with a few pillars to get behind.
 */
public record GlassTowerFeature() implements Feature {

	public static final MapCodec<GlassTowerFeature> CODEC = MapCodec.unit(new GlassTowerFeature());
	private static final int WALL = 9, STOREY = 6, TOP = Post.TERRACE, RIM = 13, CUT = 21;

	@Override
	public MapCodec<GlassTowerFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		w.ground(RIM - 1, 14, Blocks.SMOOTH_STONE, Blocks.STONE);
		for (int floor = 0; floor < TOP; floor += STOREY) {
			storey(w, floor);
			furnish(w, floor / STOREY, floor);
		}
		terrace(w);
		for (int floor = 0; floor < TOP; floor += STOREY) flights(w, floor);
		entrance(w);
		w.transmitter(Post.GLASS_TOWER);
		w.caches(Post.GLASS_TOWER, Direction.SOUTH);
		return true;
	}

	private static void storey(Works w, int floor) {
		Block white = Works.concrete(DyeColor.WHITE), grey = Works.concrete(DyeColor.GRAY), glass = Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE);
		w.room(-WALL, floor - 1, -WALL, WALL, floor + STOREY - 1, WALL, glass, Works.concrete(DyeColor.LIGHT_GRAY), white);
		for (int i = -WALL; i <= WALL; i++) for (int side = -WALL; side <= WALL; side += 2 * WALL) {
			// A white band at each floor, and steel between the panes.
			w.put(i, floor - 1, side, white);
			w.put(side, floor - 1, i, white);
			w.put(i, floor + STOREY - 1, side, white);
			w.put(side, floor + STOREY - 1, i, white);
			if (Math.abs(i) == WALL || i % 3 == 0) for (int y = floor; y < floor + STOREY - 1; y++) {
				w.put(i, y, side, grey);
				w.put(side, y, i, grey);
			}
		}
		for (int x = 2; x <= 6; x += 4) for (int z = -6; z <= 6; z += 6) w.put(x, floor + STOREY - 1, z, Blocks.SEA_LANTERN);
		w.put(-5, floor + STOREY - 1, -5, Blocks.SEA_LANTERN);
		w.fill(-8, floor, 0, -2, floor + STOREY - 2, 8, grey);
	}

	private static void furnish(Works w, int number, int y) {
		Block dark = Blocks.DARK_OAK_PLANKS, quartz = Blocks.SMOOTH_QUARTZ;
		if (number == 0) {
			w.fill(3, y, -5, 7, y, -5, quartz);
			w.put(3, y, -6, quartz);
			w.put(7, y, -6, quartz);
			w.put(-7, y, -7, Blocks.FLOWERING_AZALEA);
			w.put(8, y, 8, Blocks.FLOWERING_AZALEA);
			return;
		}
		switch (number % 4) {
			case 1 -> { // desks
				for (int z = -6; z <= 6; z += 4) {
					w.fill(4, y, z, 6, y, z, dark);
					w.put(5, y + 1, z, Blocks.LANTERN);
				}
				w.fill(-7, y, -8, -3, y + 1, -8, Blocks.BOOKSHELF);
			}
			case 2 -> { // a workshop
				w.fill(8, y, -7, 8, y, 7, quartz);
				w.put(8, y + 1, -4, Blocks.BREWING_STAND);
				w.fill(3, y, -2, 4, y, 1, Blocks.IRON_BLOCK);
				w.put(-7, y, -7, Blocks.SMITHING_TABLE);
				w.put(-6, y, -7, Blocks.BLAST_FURNACE);
			}
			case 3 -> { // a room to meet in
				w.fill(3, y, -3, 5, y, 3, dark);
				Block seat = Works.concrete(DyeColor.BLUE);
				for (int z = -3; z <= 3; z += 2) {
					w.put(1, y, z, seat);
					w.put(7, y, z, seat);
				}
				w.put(-7, y, -7, Blocks.AZALEA);
			}
			default -> { // where one rests
				w.fill(8, y, -4, 8, y, 4, Works.concrete(DyeColor.LIGHT_GRAY));
				w.fill(4, y, -1, 5, y, 1, quartz);
				w.put(8, y, 7, Blocks.FLOWERING_AZALEA);
				w.fill(-7, y, -8, -4, y + 2, -8, Blocks.BOOKSHELF);
			}
		}
	}

	/** Up three to the north, a landing, up three to the south: one comes out where one went in, one floor higher. */
	private static void flights(Works w, int y) {
		Block solid = Blocks.SMOOTH_STONE;
		w.fill(-7, y, 1, -3, y + STOREY - 1, 7, Blocks.AIR);
		w.fill(-5, y, 3, -5, y + STOREY - 1, 5, Works.concrete(DyeColor.WHITE));
		w.fill(-7, y + 2, 1, -3, y + 2, 2, solid);
		for (int step = 0; step < 3; step++) for (int x = 0; x <= 1; x++) {
			w.put(-7 + x, y + step, 5 - step, Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
			w.put(-4 + x, y + 3 + step, 3 + step, Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		}
		w.fill(-7, y + STOREY - 1, 6, -3, y + STOREY - 1, 7, solid);
		w.put(-5, y + 4, 0, Blocks.SEA_LANTERN);
		w.put(-5, y + 3, 8, Blocks.SEA_LANTERN);
		w.fill(-2, y, 6, -2, y + 2, 7, Blocks.AIR);
	}

	private static void entrance(Works w) {
		w.fill(1, 0, WALL, 5, 3, WALL, Blocks.AIR);
		w.fill(0, 4, WALL, 6, 4, WALL + 2, Works.concrete(DyeColor.WHITE));
		w.fill(0, 0, WALL + 2, 0, 3, WALL + 2, Works.concrete(DyeColor.GRAY));
		w.fill(6, 0, WALL + 2, 6, 3, WALL + 2, Works.concrete(DyeColor.GRAY));
	}

	private static void terrace(Works w) {
		Block white = Works.concrete(DyeColor.WHITE), grey = Works.concrete(DyeColor.GRAY), pale = Works.concrete(DyeColor.LIGHT_GRAY);
		for (int x = -RIM; x <= RIM; x++) for (int z = -RIM; z <= RIM; z++) {
			int far = Math.max(Math.abs(x), Math.abs(z)), sum = Math.abs(x) + Math.abs(z);
			if (sum > CUT) continue;
			boolean edge = far == RIM || sum == CUT;
			for (int y = TOP; y < TOP + 8; y++) w.put(x, y, z, Blocks.AIR);
			w.put(x, TOP - 1, z, edge ? white : (x + z & 1) == 0 && far > 9 ? grey : pale);
			if (far >= WALL) w.put(x, TOP - 2, z, edge ? grey : white);
			// High enough that nobody is thrown over it.
			if (edge) {
				w.put(x, TOP, z, (x + z) % 4 == 0 ? grey : Blocks.GLASS);
				w.put(x, TOP + 1, z, (x + z) % 4 == 0 ? grey : Blocks.GLASS);
			}
		}
		// The head of the staircase, and pillars to stand behind.
		w.fill(-8, TOP, 0, -2, TOP + 3, 8, white);
		w.fill(-8, TOP + 3, 0, -2, TOP + 3, 8, grey);
		w.fill(-7, TOP, 1, -3, TOP + 2, 7, Blocks.AIR);
		w.fill(-7, TOP, 5, -5, TOP, 5, Blocks.IRON_BARS);
		w.fill(-2, TOP, 6, -2, TOP + 2, 7, Blocks.AIR);
		w.put(-5, TOP + 3, 4, Blocks.SEA_LANTERN);
		for (int[] at : new int[][]{{-7, -5}, {6, -5}, {6, 5}}) {
			w.fill(at[0], TOP, at[1], at[0] + 1, TOP + 3, at[1] + 1, grey);
			w.fill(at[0], TOP + 4, at[1], at[0] + 1, TOP + 4, at[1] + 1, Blocks.SEA_LANTERN);
		}
		for (int[] at : new int[][]{{0, -4}, {0, 4}, {9, 0}}) w.put(at[0], TOP - 1, at[1], Blocks.SEA_LANTERN);
		// The machine, a step above the rest and nothing over it.
		w.fill(-2, TOP, -11, 2, TOP, -9, white);
		for (int x = -2; x <= 2; x++) w.put(x, TOP, -8, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
		w.put(Post.DEVICE.getX(), Post.DEVICE.getY(), Post.DEVICE.getZ(), InvasionBlocks.PORTAL_DEVICE);
	}
}
