package com.mcumod.phases.phase1.ability;

/**
 * What spinning Mjolnir first is worth to its throw, as shares of a plain one.
 *
 * @param damage   of the blow
 * @param players  the same against a player: half the bonus
 * @param speed    as it leaves the hand
 * @param distance before it turns back
 */
public record SpunThrow(float damage, float players, float speed, float distance) {

	/** Speed a thrown weapon leaves the hand with, in blocks a tick, and the share of it kept each tick (vanilla's drag in the air). */
	public static final float PLAIN_SPEED = 1.8f;
	private static final double KEPT = 0.99;
	/** Ticks a plain throw lasts before the weapon turns back. */
	public static final int PLAIN_TICKS = 24;

	/** @param ticks spent spinning, {@link SpinMotion#FULL_AFTER} being as much as it takes */
	public static SpunThrow after(float ticks) {
		float charge = Math.clamp(ticks / SpinMotion.FULL_AFTER, 0f, 1f);
		return new SpunThrow(1 + 0.6f * charge, 1 + 0.3f * charge, 1 + 0.5f * charge, 1 + charge);
	}

	/** Ticks to fly before turning back. Fewer than one would think: faster, it gets there sooner, but the air slows it down. */
	public int ticks() {
		double plain = 1 - Math.pow(KEPT, PLAIN_TICKS + 1);
		return (int) Math.round(Math.log(1 - plain * distance / speed) / Math.log(KEPT)) - 1;
	}

	/** Blocks covered in a straight line before turning back. */
	public double reach() {
		return PLAIN_SPEED * speed * KEPT * (1 - Math.pow(KEPT, ticks() + 1)) / (1 - KEPT);
	}
}
