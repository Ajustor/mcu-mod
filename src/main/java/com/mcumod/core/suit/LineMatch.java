package com.mcumod.core.suit;

import java.util.Arrays;

/**
 * Which of the things in the chests goes into which slot of a recipe. A slot may take several of them and two slots may want the same, so that
 * the first that comes is not always the right one: one that is taken makes way if it can be something else. No Minecraft types, unit-tested.
 */
public final class LineMatch {

	public static final int NONE = -1;

	private final long[] stock;
	private final int[][] wanted;
	private final int[] given;

	private LineMatch(long[] stock, int[][] wanted, int[] given) {
		this.stock = stock;
		this.wanted = wanted;
		this.given = given;
	}

	/**
	 * As many slots as can be are filled, with what is only for want of anything better as late as can be.
	 *
	 * @param stock how much there is of each thing
	 * @param good  for each slot, the things it takes, the first of them first
	 * @param poor  for each slot, those it only takes when nothing else is there
	 * @return for each slot the thing that goes in it, or {@link #NONE}
	 */
	public static int[] assign(long[] stock, int[][] good, int[][] poor) {
		int[] given = new int[good.length];
		Arrays.fill(given, NONE);
		new LineMatch(stock, good, given).fill();
		int[][] all = new int[good.length][];
		for (int i = 0; i < all.length; i++) {
			all[i] = Arrays.copyOf(good[i], good[i].length + poor[i].length);
			System.arraycopy(poor[i], 0, all[i], good[i].length, poor[i].length);
		}
		new LineMatch(stock, all, given).fill();
		return given;
	}

	private void fill() {
		for (int slot = 0; slot < given.length; slot++) if (given[slot] == NONE) find(slot, new boolean[stock.length]);
	}

	private boolean find(int slot, boolean[] seen) {
		for (int thing : wanted[slot]) {
			if (seen[thing]) continue;
			seen[thing] = true;
			if (left(thing) > 0) {
				given[slot] = thing;
				return true;
			}
			for (int other = 0; other < given.length; other++) {
				if (given[other] != thing || !find(other, seen)) continue;
				given[slot] = thing;
				return true;
			}
		}
		return false;
	}

	private long left(int thing) {
		long left = stock[thing];
		for (int one : given) if (one == thing) left--;
		return left;
	}
}
