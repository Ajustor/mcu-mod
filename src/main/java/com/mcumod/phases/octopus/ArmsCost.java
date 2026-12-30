package com.mcumod.phases.octopus;

/** What everything the arms do takes out of their battery, in FE. No Minecraft types, unit-tested. */
public final class ArmsCost {

	/** One blow; one of four in a row; an enemy seized, held for a tick, thrown; somebody squeezed, or swung at others. */
	public static final int STRIKE = 60, SERIES = 45, GRAB = 300, HOLD = 2, THROW = 150, EMBRACE = 900, SWING = 250;
	/** A shot stopped, a blow softened for each point of it; two arms crossed for a tick, and for each point they stop. */
	public static final int STOP = 200, SOFTEN = 40, GUARD = 3, BLOCK = 120;
	/** A block dug with them. */
	public static final int DIG = 25;
	/** Two arms on their own for a while; something brought back; half a heart given back, or a point of a suit. */
	public static final int FREE = 1500, FETCH = 20, MEND = 220, REPAIR = 80;
	/** To be carried for a second, and for each block over the ground. */
	public static final int CARRY = 100, HIGHER = 25;
	/** Those with a grip of steel. */
	private static final float GREEDY = 1.2f;
	/** However much one has learnt. */
	private static final float MOST_SAVED = 0.75f;

	private ArmsCost() {
	}

	/** @param saving share of it one has learnt to do without */
	public static float of(float base, float saving, boolean greedy) {
		return base * (1f - Math.clamp(saving, 0f, MOST_SAVED)) * (greedy ? GREEDY : 1f);
	}

	/** For one tick in the air. @param height blocks over what they stand on; hanging from a wall costs as much as being low */
	public static float carried(double height) {
		return (float) (CARRY + HIGHER * Math.max(0, height)) / 20f;
	}
}
