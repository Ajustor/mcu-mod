package com.mcumod.phases.multiverse;

/** When the sky tears by itself, for how long, and where that leads. Pure. */
public final class RiftRules {

	public static final int MINUTE = 1200;
	/** Ticks it stays open, and how long before the end one is told. */
	public static final int LASTS = 4800, WARNING = 600;
	/** From the player it opens for: near enough to be seen, not on top of them. */
	public static final double NEAREST = 20, FARTHEST = 44;
	/** Of the tear above the ground. */
	public static final double HEIGHT = 34;

	private RiftRules() {
	}

	/** Out of ours, to any other; out of another, home: nobody stays lost. */
	public static int leads(int here, int roll) {
		return here == 0 ? 1 + Math.floorMod(roll, UniverseRules.COUNT - 1) : 0;
	}

	/** Ticks between two of them in that universe. */
	public static long rest(int here) {
		return here == 0 ? 48_000 : 6_000;
	}

	/** Asked once a minute for each player: one time out of that many. */
	public static int rare(int here) {
		return here == 0 ? 120 : 4;
	}

	/** @param snapped whether somebody ever snapped their fingers: it is what tore the sky, @param since ticks since the last one there, @param roll from 0 to {@link #rare}, not included */
	public static boolean may(boolean snapped, int here, long since, int roll) {
		return snapped && roll == 0 && since >= rest(here);
	}

	public static boolean warns(int left) {
		return left == WARNING;
	}
}
