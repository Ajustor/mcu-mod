package com.mcumod.assistant;

/** Goes off once when something gets low, and not again until it is clearly better. */
public final class Alarm {

	private final float low, better;
	private boolean rang;

	/** Both between 0 and 1, of what is full. */
	public Alarm(float low, float better) {
		this.low = low;
		this.better = better;
	}

	/** True the one time to speak up. */
	public boolean rings(float left) {
		if (left >= better) rang = false;
		if (rang || left >= low) return false;
		rang = true;
		return true;
	}

	public void reset() {
		rang = false;
	}
}
