package com.mcumod.core.matter;

/**
 * What a body is doing, a bit for each thing, without the hesitations: one that has just begun has to last a little before it counts,
 * and one that stops still counts for a while. No Minecraft types, unit-tested.
 */
public final class Needs {

	private final int[] rises, lingers, since;
	private int asked, held;

	/**
	 * @param rises   ticks each one has to last before it counts, 0 for at once
	 * @param lingers ticks each one still counts after it stopped
	 */
	public Needs(int[] rises, int[] lingers) {
		this.rises = rises.clone();
		this.lingers = lingers.clone();
		since = new int[rises.length];
	}

	/** @param now what the body is doing at this tick; @return what counts */
	public int tick(int now) {
		for (int i = 0; i < since.length; i++) {
			int bit = 1 << i;
			since[i] = (now & bit) == (asked & bit) ? since[i] + 1 : 0;
			if ((now & bit) != 0 && since[i] >= rises[i]) held |= bit;
			if ((now & bit) == 0 && since[i] >= lingers[i]) held &= ~bit;
		}
		asked = now;
		return held;
	}
}
