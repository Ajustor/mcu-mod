package com.mcumod.phases.phase3.space;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.phys.Vec3;

/** Where the Benatar came down: a scorched furrow, bits of its hull, and the ship at the end of it. */
public record BenatarWreckFeature() implements Feature {

	public static final MapCodec<BenatarWreckFeature> CODEC = MapCodec.unit(new BenatarWreckFeature());
	private static final int LONG = 13, WIDE = 5;

	@Override
	public MapCodec<BenatarWreckFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		float yaw = random.nextInt(8) * 45f;
		Vec3 ahead = Vec3.directionFromRotation(0, yaw);
		for (int x = -LONG; x <= LONG; x++) for (int z = -LONG; z <= LONG; z++) {
			double along = x * ahead.x + z * ahead.z, side = Math.abs(x * ahead.z - z * ahead.x);
			// Narrow where it touched the ground, as wide as the ship where it stopped.
			double wide = along > 4 ? 0 : along < -4 ? 1.6 + (along + LONG) * 0.2 : WIDE;
			if (along < -LONG || side > wide + random.nextFloat()) continue;
			BlockPos top = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR_WG, origin.offset(x, 0, z));
			if (Math.abs(top.getY() - origin.getY()) > 5) continue;
			for (int up = 0; up < 6; up++) put(level, top.above(up), Blocks.AIR);
			float what = random.nextFloat();
			put(level, top.below(), what < 0.08f ? Blocks.MAGMA_BLOCK : what < 0.4f ? Blocks.COARSE_DIRT : what < 0.6f ? Blocks.GRAVEL : what < 0.72f ? Blocks.BLACKSTONE : Blocks.ROOTED_DIRT);
			if (side > 3.4 && random.nextFloat() < 0.12f) {
				put(level, top, random.nextBoolean() ? Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY) : random.nextBoolean() ? Blocks.CONCRETE.pick(DyeColor.ORANGE) : Blocks.IRON_BARS);
			}
		}
		Benatar ship = Benatar.wreck(level.getLevel());
		BlockPos rest = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin);
		// Its box is wide: on a slope it lies on the highest block under it.
		int y = rest.getY();
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) y = Math.max(y, Math.min(origin.getY() + 4, level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, origin.offset(x, 0, z)).getY()));
		ship.snapTo(origin.getX() + 0.5, y, origin.getZ() + 0.5, yaw, 0f);
		level.addFreshEntityWithPassengers(ship);
		return true;
	}

	private static void put(WorldGenLevel level, BlockPos pos, Block block) {
		level.setBlock(pos, block.defaultBlockState(), 2);
	}
}
