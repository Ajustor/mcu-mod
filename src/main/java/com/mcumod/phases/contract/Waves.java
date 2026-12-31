package com.mcumod.phases.contract;

/** Those who attack a position: three times, each once the one before has fallen, or has taken too long. No game class in here. */
public final class Waves {

	public static final int COUNT = 3;
	/** Ticks from the arrival to the first, and between the end of one and the next. */
	public static final int FIRST = 200, REST = 400;
	/** One that is not over by then does not hold up the next. */
	public static final int LONGEST = 1800;
	/** Held for that long against the last: whoever is left gives up. */
	public static final int LAST = 3600;

	private int wave, clock;
	private boolean on;

	public Waves() {
	}

	public Waves(int wave, int clock, boolean on) {
		this.wave = wave;
		this.clock = clock;
		this.on = on;
	}

	/** One tick. @param left whether some of those who came are left, or are still to come @return whether one begins now */
	public boolean tick(boolean left) {
		if (isOver()) return false;
		clock++;
		if (!on) return clock >= (wave == 0 ? FIRST : REST) && begin();
		if (left && clock < (wave == COUNT ? LAST : LONGEST)) return false;
		if (left && wave < COUNT) return begin();
		on = false;
		clock = 0;
		return false;
	}

	private boolean begin() {
		wave++;
		on = true;
		clock = 0;
		return true;
	}

	/** Which one, from 1; the one before between two of them, 0 before the first. */
	public int wave() {
		return wave;
	}

	/** Ticks since it began, or since the last one was over. */
	public int clock() {
		return clock;
	}

	public boolean isOn() {
		return on;
	}

	/** They were all held. */
	public boolean isOver() {
		return wave == COUNT && !on;
	}

	/** Where the next comes from, in radians: never the way of the one before. @param first of the first, anything */
	public static double angle(double first, int wave) {
		return first + (wave - 1) * Math.PI * 2 / COUNT;
	}
}
