package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class LineMatchTest {

	private static final int[][] NO = {{}, {}, {}, {}};

	private static int[][] none(int slots) {
		return java.util.Arrays.copyOf(NO, slots);
	}

	@Test
	void eachTakesWhatItWants() {
		assertArrayEquals(new int[]{0, 0, 1}, LineMatch.assign(new long[]{5, 1}, new int[][]{{0}, {0}, {1}}, none(3)));
		assertArrayEquals(new int[]{0, 0, LineMatch.NONE}, LineMatch.assign(new long[]{2, 0}, new int[][]{{0}, {0}, {0, 1}}, none(3)));
	}

	/** The first slot takes any plank, the second only oak: the first gives way. */
	@Test
	void oneThatIsTakenMakesWay() {
		assertArrayEquals(new int[]{1, 0}, LineMatch.assign(new long[]{1, 1}, new int[][]{{0, 1}, {0}}, none(2)));
		assertArrayEquals(new int[]{2, 1, 0}, LineMatch.assign(new long[]{1, 1, 1}, new int[][]{{0, 1, 2}, {0, 1}, {0}}, none(3)));
	}

	/** What has a name is left alone for as long as there is another. */
	@Test
	void whatIsDearGoesLast() {
		assertArrayEquals(new int[]{1, 1}, LineMatch.assign(new long[]{1, 2}, new int[][]{{1}, {1}}, new int[][]{{0}, {0}}));
		int[] both = LineMatch.assign(new long[]{2, 1}, new int[][]{{1}, {1}}, new int[][]{{0}, {0}});
		java.util.Arrays.sort(both);
		assertArrayEquals(new int[]{0, 1}, both, "one of each: the other is not left aside");
	}

	/** Against every way there is to do it. */
	@Test
	void noSlotIsLeftEmptyThatCouldBeFilled() {
		Random random = new Random(7);
		for (int run = 0; run < 2000; run++) {
			long[] stock = new long[4];
			for (int i = 0; i < stock.length; i++) stock[i] = random.nextInt(3);
			int[][] good = new int[4][], poor = new int[4][];
			for (int i = 0; i < 4; i++) {
				good[i] = random.ints(0, 4).distinct().limit(random.nextInt(3)).toArray();
				int[] taken = good[i];
				poor[i] = random.ints(0, 4).distinct().limit(2).filter(one -> java.util.Arrays.stream(taken).noneMatch(two -> one == two)).toArray();
			}
			int[] given = LineMatch.assign(stock, good, poor);
			long[] left = stock.clone();
			int filled = 0;
			for (int i = 0; i < 4; i++) {
				if (given[i] == LineMatch.NONE) continue;
				int thing = given[i];
				assertTrue(java.util.stream.IntStream.concat(java.util.Arrays.stream(good[i]), java.util.Arrays.stream(poor[i])).anyMatch(one -> one == thing));
				assertTrue(--left[thing] >= 0, "more than there is");
				filled++;
			}
			assertEquals(most(0, stock, good, poor), filled);
		}
	}

	private static int most(int slot, long[] stock, int[][] good, int[][] poor) {
		if (slot == good.length) return 0;
		int most = most(slot + 1, stock, good, poor);
		for (int[][] some : new int[][][]{good, poor}) for (int thing : some[slot]) {
			if (stock[thing] <= 0) continue;
			stock[thing]--;
			most = Math.max(most, 1 + most(slot + 1, stock, good, poor));
			stock[thing]++;
		}
		return most;
	}
}
