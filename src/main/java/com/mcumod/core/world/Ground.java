package com.mcumod.core.world;

import java.util.stream.IntStream;
import net.minecraft.util.Mth;

/**
 * The land around the middle of a place as it was before it, known from a few heights that depend on the seed alone. Heights are where
 * the feet of whoever stands there are.
 */
public final class Ground {

	/** What covers it. */
	public enum Cover {
		GRASS, SNOW, SAND, RED_SAND
	}

	/** Blocks from the middle to the edge of what is known, and between two heights. */
	public static final int REACH = 32, STEP = 4;
	public static final int SIDE = REACH * 2 / STEP + 1;

	/** How high the land is there, counted from the middle. */
	public interface Heights {
		int at(int x, int z);
	}

	private static final int ODD = 5;

	private final int[] heights;
	private final Cover cover;

	/** @param heights line after line towards the south, each from west to east */
	public Ground(int[] heights, Cover cover) {
		if (heights.length != SIDE * SIDE) throw new IllegalArgumentException("not a land: " + heights.length);
		this.heights = heights;
		this.cover = cover;
	}

	public static Ground measure(Heights heights, Cover cover) {
		int[] all = new int[SIDE * SIDE];
		for (int i = 0; i < all.length; i++) all[i] = heights.at(i % SIDE * STEP - REACH, i / SIDE * STEP - REACH);
		return new Ground(all, cover);
	}

	public int[] heights() {
		return heights;
	}

	public Cover cover() {
		return cover;
	}

	/** Without the mouth of a cave or a needle of rock, narrower than what is known: nothing is to be built for them. */
	public Ground mended() {
		int[] all = heights.clone();
		for (int i = 0; i < all.length; i++) {
			int x = i % SIDE, z = i / SIDE;
			int[] around = IntStream.range(0, 9).filter(k -> k != 4 && x + k % 3 > 0 && x + k % 3 <= SIDE && z + k / 3 > 0 && z + k / 3 <= SIDE).map(k -> heights[(z + k / 3 - 1) * SIDE + x + k % 3 - 1]).sorted().toArray();
			int usual = around[around.length / 2];
			if (Math.abs(heights[i] - usual) > ODD) all[i] = usual;
		}
		return new Ground(all, cover);
	}

	private double sample(int i, int j) {
		return heights[Mth.clamp(j, 0, SIDE - 1) * SIDE + Mth.clamp(i, 0, SIDE - 1)];
	}

	/** Between the heights known, without steps. */
	public double at(double x, double z) {
		double u = Mth.clamp((x + REACH) / STEP, 0, SIDE - 1), v = Mth.clamp((z + REACH) / STEP, 0, SIDE - 1);
		int i = (int) u, j = (int) v;
		return Mth.lerp2(u - i, v - j, sample(i, j), sample(i + 1, j), sample(i, j + 1), sample(i + 1, j + 1));
	}

	/** From the lowest to the highest, that far around the middle. */
	public int spread(double within) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int i = 0; i < heights.length; i++) {
			if (Math.hypot(i % SIDE * STEP - REACH, i / SIDE * STEP - REACH) > within) continue;
			low = Math.min(low, heights[i]);
			high = Math.max(high, heights[i]);
		}
		return high - low;
	}

	/** The height as much of the land is above as below, that far around the middle. */
	public int level(double within) {
		int[] near = IntStream.range(0, heights.length).filter(i -> Math.hypot(i % SIDE * STEP - REACH, i / SIDE * STEP - REACH) <= within).map(i -> heights[i]).sorted().toArray();
		return near[near.length / 2];
	}
}
