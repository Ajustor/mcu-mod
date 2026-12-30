package com.mcumod.core.suit;

/**
 * The blocks of the floor that the suit-up platform takes the place of, counted from the middle one. Turns are quarters, clockwise seen from
 * above, from the way {@link PlatformRig} looks at it: its entrance to the north. No Minecraft types, unit-tested.
 */
public final class PlatformCells {

	/** From the middle to an edge, along a side, and all of them. */
	public static final int REACH = 2, SIDE = 2 * REACH + 1, COUNT = SIDE * SIDE;
	public static final int MIDDLE = index(0, 0);

	private PlatformCells() {
	}

	public static int index(int x, int z) {
		return (z + REACH) * SIDE + x + REACH;
	}

	public static int x(int index) {
		return index % SIDE - REACH;
	}

	public static int z(int index) {
		return index / SIDE - REACH;
	}

	/** Which way the x of a cell goes once turned. */
	public static int turnedX(int x, int z, int quarters) {
		return switch (quarters & 3) {
			case 0 -> x;
			case 1 -> -z;
			case 2 -> -x;
			default -> z;
		};
	}

	public static int turnedZ(int x, int z, int quarters) {
		return turnedX(z, -x, quarters);
	}

	/** The hatch in that cell of a platform turned that way, or -1: each of them is in a corner. */
	public static int hatch(int x, int z, int quarters) {
		if (Math.abs(x) != REACH || Math.abs(z) != REACH) return -1;
		int across = turnedX(x, z, -quarters), along = turnedZ(x, z, -quarters);
		return (along > 0 ? 0 : 2) + (across > 0 ? 0 : 1);
	}

	/** Whether one falls into it: its leaves are apart, and its rack is still down. */
	public static boolean gapes(int hatch, float beat) {
		return PlatformRig.hatch(hatch, beat) > 0.4f && PlatformRig.rack(hatch, beat) < -0.25f;
	}
}
