package com.mcumod.phases.stark;

import java.util.function.BooleanSupplier;

/** The ingot being used in a reactor. */
public final class PalladiumBurn {

	private int left;

	/**
	 * A tick of work.
	 *
	 * @param lasts ticks an ingot lasts, 0 when none is needed
	 * @param ingot takes the next one, false if there is none; only asked once the one before is used up
	 */
	public boolean tick(int lasts, BooleanSupplier ingot) {
		if (lasts <= 0) return true;
		if (left <= 0 && ingot.getAsBoolean()) left = lasts;
		if (left <= 0) return false;
		left--;
		return true;
	}

	/** Ticks. */
	public int left() {
		return left;
	}

	void set(int left) {
		this.left = left;
	}
}
