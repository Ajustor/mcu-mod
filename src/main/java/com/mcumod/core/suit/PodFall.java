package com.mcumod.core.suit;

/**
 * Whether the Mark VII can shut on somebody who falls, and how fast it has to: all of it before the ground if there is time, and at the very
 * least the suit against their back. With less than that it comes as it does to who stands. No Minecraft types, unit-tested.
 */
public final class PodFall {

	/** Blocks of air it takes. */
	public static final double HEIGHT = 20;
	/** How much faster than its usual pace the sequence may go. */
	public static final float FASTEST = 2.5f;
	/** Farther down than that, there is time for anything. */
	public static final double DEEP = 160;
	/** What the air leaves of a speed each tick. */
	private static final double DRAG = 0.98;
	/** Ticks kept between the end of it and the ground: the suit takes that long to stop them. */
	private static final int SPARE = 8;

	private PodFall() {
	}

	/** Ticks before the ground. @param speed down, in blocks a tick @param gravity what a tick adds to it */
	public static int ticks(double height, double speed, double gravity) {
		double left = Math.min(height, DEEP), down = Math.max(0, speed);
		int ticks = 0;
		while (left > 0 && ticks < 400) {
			left -= down;
			down = (down + gravity) * DRAG;
			if (left > 0) ticks++;
		}
		return ticks;
	}

	/** Blocks in so many ticks, with the same. */
	public static double blocks(int ticks, double speed, double gravity) {
		double down = Math.max(0, speed), all = 0;
		for (int i = 0; i < ticks; i++) {
			all += down;
			down = (down + gravity) * DRAG;
		}
		return all;
	}

	/** Ticks a pod may take to catch up with them, with all of the sequence before the ground after that; none if less than 1. */
	public static int spare(double height, double speed, double gravity) {
		return height < HEIGHT ? 0 : ticks(height, speed, gravity) - SPARE - (int) Math.ceil(PodSequence.LENGTH / FASTEST);
	}

	/** The pace of the sequence in that fall, or 0 when it is too short for it. */
	public static float pace(double height, double speed, double gravity) {
		if (height < HEIGHT) return 0f;
		int left = ticks(height, speed, gravity);
		if (left * FASTEST < PodSequence.BACK) return 0f;
		return Math.clamp((float) PodSequence.LENGTH / Math.max(1, left - SPARE), 1f, FASTEST);
	}
}
