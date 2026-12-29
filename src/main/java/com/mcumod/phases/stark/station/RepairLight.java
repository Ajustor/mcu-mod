package com.mcumod.phases.stark.station;

import com.mcumod.core.suit.SuitPiece;

/**
 * The thin light that goes up and down a piece while it is repaired, and where its sparks come from: the same for both. In blocks, around the
 * middle of the platform. No Minecraft in it.
 *
 * @param low  over the platform
 * @param wide from the middle to the side, deep: to the front
 */
public record RepairLight(double low, double high, double wide, double deep) {

	/** Ticks to go up and come back. */
	public static final int PERIOD = 60;
	/** One spark in about so many ticks. */
	static final int SPARK = 6;

	public static RepairLight of(SuitPiece piece) {
		return switch (piece) {
			case BOOTS -> new RepairLight(0.04, 0.32, 0.31, 0.23);
			case LEGS -> new RepairLight(0.34, 0.76, 0.32, 0.21);
			case CHEST -> new RepairLight(0.78, 1.42, 0.58, 0.24);
			case HELMET -> new RepairLight(1.48, 1.9, 0.31, 0.31);
		};
	}

	/** Slower at both ends. @param time in ticks */
	public double height(double time) {
		return low + (high - low) * (0.5 - 0.5 * Math.cos(2 * Math.PI * time / PERIOD));
	}

	/** Around the piece, as the plates are: a square with round corners. @param angle 0 for the front */
	public double side(double angle) {
		return wide * soft(Math.sin(angle));
	}

	public double front(double angle) {
		return deep * soft(Math.cos(angle));
	}

	private static double soft(double value) {
		return Math.signum(value) * Math.sqrt(Math.abs(value));
	}
}
