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

/** One of the houses around the church of Sokovia: plaster gone pale, a steep roof, and not much left of one corner. */
public record SokoviaHouseFeature() implements Feature {

	public static final MapCodec<SokoviaHouseFeature> CODEC = MapCodec.unit(new SokoviaHouseFeature());
	private static final int X = 4, Z = 3;

	@Override
	public MapCodec<SokoviaHouseFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
		if (!level.getFluidState(origin.below()).isEmpty()) return false;
		Works w = new Works(level, random, origin);
		int high = random.nextBoolean() ? 8 : 5, door = random.nextBoolean() ? 1 : -1;
		Block plaster = switch (random.nextInt(4)) {
			case 0 -> Blocks.DYED_TERRACOTTA.pick(DyeColor.YELLOW);
			case 1 -> Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE);
			case 2 -> Blocks.DYED_TERRACOTTA.pick(DyeColor.PINK);
			default -> Blocks.CALCITE;
		};
		for (int x = -X - 1; x <= X + 1; x++) for (int z = -Z - 1; z <= Z + 1; z++) {
			for (int y = 0; y < high + 6; y++) w.put(x, y, z, Blocks.AIR);
			w.put(x, -1, z, Blocks.COBBLESTONE);
			for (int y = -2; y >= -10 && !level.getBlockState(origin.offset(x, y, z)).isSolidRender(); y--) w.put(x, y, z, Blocks.STONE);
		}
		// Worn away from one corner: the higher and the nearer to it, the less is left.
		int cx = random.nextBoolean() ? X : -X, cz = random.nextBoolean() ? Z : -Z;
		double worn = 2.5 + random.nextDouble() * 4;
		for (int x = -X; x <= X; x++) for (int z = -Z; z <= Z; z++) {
			boolean wall = Math.abs(x) == X || Math.abs(z) == Z, corner = Math.abs(x) == X && Math.abs(z) == Z;
			double left = Math.hypot(x - cx, z - cz) * 1.7 - worn + high * 0.55 + random.nextDouble();
			for (int y = 0; y <= high + Z; y++) {
				if (y > left && Math.hypot(x - cx, z - cz) < 6) continue;
				if (y >= high) {
					int slope = high + Z - Math.abs(z);
					if (y < slope && Math.abs(x) == X) w.put(x, y, z, plaster);
					if (y != slope) continue;
					w.put(x, y, z, z == 0 ? Blocks.BRICKS.defaultBlockState() : Blocks.BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, z < 0 ? Direction.SOUTH : Direction.NORTH));
				} else if (y == 4 && high > 5 || !wall && y == high - 1) w.put(x, y, z, Blocks.DARK_OAK_PLANKS);
				else if (wall) {
					boolean window = !corner && y % 4 == 2 && (Math.abs(x) == X ? z == 0 : Math.abs(x) == 2);
					w.put(x, y, z, corner ? Blocks.STONE_BRICKS : window ? random.nextInt(3) == 0 ? Blocks.AIR : Blocks.GLASS : y == 0 ? Blocks.COBBLESTONE : plaster);
				}
			}
		}
		for (int y = 0; y < 3; y++) w.put(0, y, door * Z, Blocks.AIR);
		w.put(door * 2, 0, -door * (Z - 1), Blocks.BARREL);
		for (int i = 0; i < 9; i++) {
			int x = cx + random.nextInt(4) - 2, z = cz + random.nextInt(4) - 2;
			if (Math.abs(x) <= X + 1 && Math.abs(z) <= Z + 1) w.put(x, 0, z, random.nextBoolean() ? Blocks.COBBLESTONE : Blocks.BRICKS);
		}
		return true;
	}
}
