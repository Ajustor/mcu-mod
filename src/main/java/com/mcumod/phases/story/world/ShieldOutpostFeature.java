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

/** Glass, steel and an antenna one sees from afar: where S.H.I.E.L.D. listens, and where Nick Fury waits. */
public record ShieldOutpostFeature() implements Feature {

	public static final MapCodec<ShieldOutpostFeature> CODEC = MapCodec.unit(new ShieldOutpostFeature());

	@Override
	public MapCodec<ShieldOutpostFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		Block white = Works.concrete(DyeColor.WHITE), grey = Works.concrete(DyeColor.GRAY), pale = Works.concrete(DyeColor.LIGHT_GRAY), navy = Works.concrete(DyeColor.BLUE);
		w.ground(7, 9, Blocks.SMOOTH_STONE, Blocks.STONE);
		w.room(-6, -1, -5, 6, 4, 4, white, pale, grey);
		// A band of windows on three sides, a wide door to the south.
		for (int y = 1; y <= 2; y++) {
			for (int x = -4; x <= 4; x++) if (x != 0) w.put(x, y, 4, Blocks.GLASS);
			for (int z = -2; z <= 2; z++) for (int side = -6; side <= 6; side += 12) w.put(side, y, z, Blocks.GLASS);
		}
		w.fill(-1, 0, 4, 1, 2, 4, Blocks.AIR);
		w.fill(-6, 3, 4, 6, 3, 4, grey);
		for (int x = -6; x <= 6; x += 12) for (int z = -5; z <= 4; z += 9) w.fill(x, 0, z, x, 4, z, grey);
		w.emblem(Works.EAGLE, 0, 3, -5, navy, white);
		w.fill(-1, -1, 4, 1, -1, 7, grey);
		for (int x = -4; x <= 4; x += 4) for (int z = -2; z <= 2; z += 4) w.put(x, 4, z, Blocks.SEA_LANTERN);
		// Desks along the walls, maps on them.
		for (int side = -1; side <= 1; side += 2) {
			w.put(side * 2, 0, -4, Blocks.CARTOGRAPHY_TABLE);
			w.fill(side * 5, 0, -1, side * 5, 0, 1, Blocks.SMOOTH_QUARTZ);
			w.put(side * 5, 0, 3, Blocks.IRON_BLOCK);
		}
		w.put(-4, 0, -3, Blocks.SMITHING_TABLE);
		// On the roof, the antenna.
		w.fill(3, 5, -3, 5, 5, -1, pale);
		w.fill(4, 6, -2, 4, 8, -2, Blocks.IRON_BARS);
		for (int side = -1; side <= 1; side += 2) {
			w.put(4 + side, 8, -2, Blocks.IRON_BARS);
			w.put(4, 7, -2 + side, Blocks.IRON_BARS);
		}
		w.put(4, 9, -2, Blocks.REDSTONE_BLOCK);
		w.transmitter(Post.SHIELD_OUTPOST);
		w.caches(Post.SHIELD_OUTPOST, Direction.SOUTH);
		return true;
	}
}
