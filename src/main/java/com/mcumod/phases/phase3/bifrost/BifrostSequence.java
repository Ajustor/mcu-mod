package com.mcumod.phases.phase3.bifrost;

/** The timing of a journey, shared by the server that moves people and the clients that draw it. In ticks. */
public final class BifrostSequence {

	/** Weapon held to the sky before it opens. */
	public static final int CHARGE = 40;
	/** The column strikes at 0, takes the travellers up at LIFT, and they are elsewhere at CROSS. */
	public static final int LIFT = 4, CROSS = 16;
	/** How long the column stands, and the runes it burnt into the ground stay. */
	public static final int COLUMN = 36, BURNT = 600;

	private static final float STRIKE = 3, WITHDRAW = 12, BLINDED = 9, SIGHT_BACK = 22;

	private BifrostSequence() {
	}

	/** Width of the column, 0 to 1. */
	public static float column(float age) {
		if (age <= 0 || age >= COLUMN) return 0f;
		return Math.min(1f, Math.min(age / STRIKE, (COLUMN - age) / WITHDRAW));
	}

	/** Light left in the runes: white-hot, then embers. */
	public static float embers(float age) {
		if (age <= 0 || age >= BURNT) return 0f;
		return age <= COLUMN ? column(Math.min(age, STRIKE)) : (float) Math.pow(1 - (age - COLUMN) / (BURNT - COLUMN), 3);
	}

	/** Soot left on the ground. */
	public static float soot(float age) {
		if (age <= 0 || age >= BURNT) return 0f;
		return Math.min(1f, Math.min(age / STRIKE, (BURNT - age) / 100));
	}

	/**
	 * What a traveller sees of the colours rushing past, 0 to 1. Whole before they are moved, so that nobody sees the
	 * worlds change, and until the other one is there.
	 *
	 * @param age     since the column took them
	 * @param arrived since the other world is shown, negative before
	 */
	public static float tunnel(float age, float arrived) {
		float in = Math.clamp((age - (CROSS - BLINDED - 2)) / BLINDED, 0f, 1f);
		return arrived < 0 ? in : Math.min(in, Math.clamp(1 - arrived / SIGHT_BACK, 0f, 1f));
	}
}
