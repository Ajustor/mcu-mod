package com.mcumod.core.suit;

/**
 * The blocks of the production line: five along, two across, three up, counted from the one that keeps everything, in the middle of the back
 * row, on the ground. Turns are quarters, clockwise seen from above, from the way {@link LineRig} looks at it: its front to the north. No
 * Minecraft types, unit-tested.
 */
public final class LineCells {

	/** From the middle to an end. */
	public static final int REACH = 2, LONG = 2 * REACH + 1, DEEP = 2, HIGH = 3, COUNT = LONG * DEEP * HIGH;
	/** What one bumps into, in pixels in the frame of the rig: from x, y, z, then to x, y, z. */
	private static final float[][] SOLID = {
			{-40, 0, -15, 40, 1.6f, 15.5f}, // the slab
			{LineRig.END * 16, 1.6f, -9.7f, 40, 12.4f, 9.7f}, // the belt
			{20.3f, 1.6f, -14, 30.9f, 12, -9.6f}, // its desk
			{LineRig.END * 16 - 1, 1.6f, 10, 17.6f, 16.5f, 15.5f}, // the ledge of the arms
			{17.6f, 1.6f, 10.7f, 33.7f, 38, 15.4f}, {16.6f, 38, 9.4f, 34.6f, 41.6f, 15.5f}, // the press, and its top
			{-39.4f, 1.6f, 13, -18.6f, 32.2f, 15.3f}, {-38.8f, 32.2f, 13, -35.4f, 41.6f, 15.2f}, // the wall behind the stand, and the post of the beam
			{-38.6f, 40, -1.7f, 17.8f, 41.6f, 1.7f}, {-38.8f, 40, 1.2f, -35.4f, 41.6f, 15.2f}, {16.6f, 40, 1.2f, 19, 41.6f, 9.4f}};
	/** A suit on its stand, or some of it. */
	private static final float[] SUIT = {LineRig.STAND * 16 - 7.5f, 1.6f, -4, LineRig.STAND * 16 + 7.5f, 33, 4};

	private LineCells() {
	}

	public static int index(int x, int y, int z) {
		return (y * DEEP + z) * LONG + x + REACH;
	}

	/** Along, from the stand to the press as the rig has it: -2 to 2. */
	public static int x(int index) {
		return index % LONG - REACH;
	}

	/** 0 for the front row, 1 for the back. */
	public static int z(int index) {
		return index / LONG % DEEP;
	}

	public static int y(int index) {
		return index / LONG / DEEP;
	}

	/** The one that keeps everything. */
	public static final int HEART = index(0, 0, 1);

	/** From the heart to that one in the world, once the machine is turned. */
	public static int alongX(int index, int quarters) {
		return PlatformCells.turnedX(x(index), z(index) - 1, quarters);
	}

	public static int alongZ(int index, int quarters) {
		return PlatformCells.turnedZ(x(index), z(index) - 1, quarters);
	}

	/**
	 * What is solid in one of its blocks: from x, y, z to x, y, z each, in pixels from the corner of that block, once turned.
	 *
	 * @param suit with what stands on the stand
	 */
	public static float[][] shape(int index, int quarters, boolean suit) {
		float[][] all = new float[SOLID.length + 1][];
		int count = 0;
		for (int i = 0; i <= SOLID.length; i++) {
			float[] box = i < SOLID.length ? SOLID[i] : suit ? SUIT : null;
			if (box == null) continue;
			float[] in = new float[6];
			float[] from = {16 * x(index) - 8, 16 * y(index), 16 * z(index) - 16};
			boolean any = true;
			for (int axis = 0; axis < 3; axis++) {
				in[axis] = Math.max(0, box[axis] - from[axis]);
				in[axis + 3] = Math.min(16, box[axis + 3] - from[axis]);
				any &= in[axis + 3] - in[axis] > 0.01f;
			}
			if (any) all[count++] = turned(in, quarters);
		}
		return java.util.Arrays.copyOf(all, count);
	}

	private static float[] turned(float[] box, int quarters) {
		float[] now = box;
		for (int i = 0; i < (quarters & 3); i++) now = new float[]{16 - now[5], now[1], now[0], 16 - now[2], now[4], now[3]};
		return now;
	}
}
