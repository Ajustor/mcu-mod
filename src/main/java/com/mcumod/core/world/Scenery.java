package com.mcumod.core.world;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** What lies around a place: fallen trees, stones, a path. All of it rests on the land there is. */
public final class Scenery {

	private Scenery() {
	}

	/** From one kind of ground to the next, patch by patch and without a line between them. */
	public static Block blend(Grain grain, int x, int z, double where, List<Block> from) {
		double worn = where + (grain.patch(x, z, 5) - 0.5) * 0.3 + (grain.at(x, z) - 0.5) * 0.06;
		return from.get(Mth.clamp((int) (worn * from.size()), 0, from.size() - 1));
	}

	/**
	 * A tree on its side, its roots towards where it stood.
	 *
	 * @param burnt how much of it is charred, from the roots
	 */
	public static void fallenTree(Sketch s, int x, int z, Direction way, int length, Block log, Block charred, double burnt) {
		BlockState wood = log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis()), black = charred.defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis());
		Direction side = way.getClockWise();
		int bend = s.grain.at(x, 3, z) < 0.5 ? -1 : 1, bends = length / 2 + 1;
		// The hole it left, and the earth its roots still hold.
		for (int i = -1; i <= 1; i++) {
			s.soil(x - way.getStepX() * 2 + side.getStepX() * i, z - way.getStepZ() * 2 + side.getStepZ() * i, Blocks.COARSE_DIRT, Blocks.DIRT);
			s.rest(x + side.getStepX() * i, 0, z + side.getStepZ() * i, i == 0 ? Blocks.ROOTED_DIRT : Blocks.MANGROVE_ROOTS);
		}
		s.rest(x, 1, z, Blocks.MANGROVE_ROOTS);
		for (int i = 1; i <= length; i++) {
			int off = i >= bends ? bend : 0, px = x + way.getStepX() * i + side.getStepX() * off, pz = z + way.getStepZ() * i + side.getStepZ() * off;
			s.rest(px, 0, pz, i < length * burnt ? black : wood);
			if (i == length - 1 || i == length - 3) twig(s, px + side.getStepX() * bend, 0, pz + side.getStepZ() * bend, side.getAxis(), log);
			if (i == length - 2) twig(s, px, 1, pz, Direction.Axis.Y, log);
		}
	}

	private static void twig(Sketch s, int x, int up, int z, Direction.Axis axis, Block log) {
		s.rest(x, up, z, log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
	}

	/** What fire left of a tree that still stands. */
	public static void snag(Sketch s, int x, int z, int high, Block charred, Block log) {
		for (int y = 0; y < high; y++) s.rest(x, y, z, (y > high / 2 ? log : charred).defaultBlockState());
		Direction out = Direction.from2DDataValue((int) (s.grain.at(x, 9, z) * 4));
		if (high > 3) s.rest(x + out.getStepX(), high - 2, z + out.getStepZ(), log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, out.getAxis()));
	}

	/** Stones thrown there together: the bigger ones in the middle. */
	public static void boulder(Sketch s, int x, int z, double radius, List<Block> of) {
		Sketch.disc(x, z, radius, (i, j) -> {
			double away = Math.hypot(i - x, j - z) / radius;
			int high = (int) Math.round((1 - away * away) * radius * 0.9 + s.grain.at(i, 5, j) * 0.8);
			for (int y = -1; y < high; y++) s.rest(i, y, j, s.grain.pick(of, i, y, j));
		});
	}

	/** Along these points, x and z one after the other, worn towards its edges. */
	public static void path(Sketch s, int[][] points, double wide, List<Block> of) {
		for (int i = 0; i + 1 < points.length; i++) {
			int[] a = points[i], b = points[i + 1];
			double length = Math.hypot(b[0] - a[0], b[1] - a[1]);
			for (double t = 0; t <= length; t += 0.5) {
				double x = Mth.lerp(t / length, a[0], b[0]), z = Mth.lerp(t / length, a[1], b[1]);
				double bend = (s.grain.patch(x, z, 7) - 0.5) * 2;
				s.clear(x + bend, z + bend, wide + 2.5);
				Sketch.disc(x + bend, z + bend, wide, (px, pz) -> {
					if (Math.hypot(px - x - bend, pz - z - bend) < wide - s.grain.at(px, 11, pz) * 0.9) s.soil(px, pz, s.grain.pick(of, px, 12, pz), Blocks.DIRT);
				});
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ states

	/** Steps that rise that way. */
	public static BlockState steps(Block block, Direction up) {
		return block.defaultBlockState().setValue(StairBlock.FACING, up);
	}

	public static BlockState stepsUpsideDown(Block block, Direction up) {
		return steps(block, up).setValue(StairBlock.HALF, Half.TOP);
	}

	public static BlockState upper(Block slab) {
		return slab.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
	}

	public static BlockState along(Block log, Direction.Axis axis) {
		return log.defaultBlockState().setValue(BlockStateProperties.AXIS, axis);
	}
}
