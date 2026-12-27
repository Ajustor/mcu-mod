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

/** Sandbags, a hut, a watchtower, and the mast whose signal gives them away. */
public record HydraOutpostFeature() implements Feature {

	public static final MapCodec<HydraOutpostFeature> CODEC = MapCodec.unit(new HydraOutpostFeature());

	@Override
	public MapCodec<HydraOutpostFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		Block grey = Works.concrete(DyeColor.GRAY), black = Works.concrete(DyeColor.BLACK), red = Works.concrete(DyeColor.RED);
		w.ground(9, 13, Blocks.GRAVEL, Blocks.STONE);
		// The fence, broken by the way in.
		for (int i = -9; i <= 9; i++) for (int side = -9; side <= 9; side += 18) {
			boolean post = Math.floorMod(i, 3) == 0;
			w.put(side, 0, i, grey);
			w.put(side, 1, i, post ? grey : Blocks.IRON_BARS);
			w.put(i, 0, side, grey);
			w.put(i, 1, side, post ? grey : Blocks.IRON_BARS);
		}
		w.fill(-1, 0, 9, 1, 2, 9, Blocks.AIR);
		for (int side = -2; side <= 2; side += 4) {
			w.fill(side, 0, 9, side, 2, 9, black);
			w.put(side, 3, 9, Blocks.LANTERN);
		}
		// Sandbags to hide behind, on both sides of the yard.
		for (int side = -1; side <= 1; side += 2) {
			w.fill(Math.min(side * 3, side * 5), 0, 3, Math.max(side * 3, side * 5), 0, 3, Blocks.PACKED_MUD);
			w.put(side * 5, 0, 4, Blocks.PACKED_MUD);
		}
		// The hut.
		w.room(-8, -1, -8, -3, 3, -2, grey, Blocks.POLISHED_DEEPSLATE, black);
		w.fill(-3, 0, -5, -3, 1, -4, Blocks.AIR);
		w.fill(-8, 1, -5, -8, 1, -4, Blocks.IRON_BARS);
		w.emblem(Works.HYDRA, -6, 4, -2, red, black);
		w.put(-5, 3, -5, Blocks.SEA_LANTERN);
		w.put(-7, 0, -3, Blocks.SMITHING_TABLE);
		w.put(-4, 0, -7, Blocks.BARREL);
		// The tower, its ladder on the inside.
		for (int x = 5; x <= 7; x += 2) for (int z = 5; z <= 7; z += 2) w.fill(x, 0, z, x, 4, z, black);
		w.fill(4, 5, 4, 8, 5, 8, grey);
		for (int i = 4; i <= 8; i++) for (int side = 4; side <= 8; side += 4) {
			w.put(side, 6, i, Blocks.IRON_BARS);
			w.put(i, 6, side, Blocks.IRON_BARS);
		}
		w.fill(6, 0, 7, 6, 5, 7, black);
		w.fill(6, 0, 6, 6, 4, 6, Blocks.AIR);
		w.ladder(5, 0, 5, 6, Direction.EAST);
		w.fill(4, 0, 6, 4, 4, 6, black);
		// The mast.
		w.fill(-1, -1, -6, 1, -1, -4, black);
		w.fill(0, 0, -5, 0, 10, -5, Blocks.IRON_BARS);
		for (int y = 6; y <= 9; y += 3) for (int side = -1; side <= 1; side += 2) {
			w.put(side, y, -5, Blocks.IRON_BARS);
			w.put(0, y, -5 + side, Blocks.IRON_BARS);
		}
		w.put(0, 11, -5, Blocks.REDSTONE_BLOCK);
		w.transmitter(Post.HYDRA_OUTPOST);
		w.caches(Post.HYDRA_OUTPOST, Direction.SOUTH);
		return true;
	}
}
