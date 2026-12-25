package com.mcumod.core.suit;

/** Stepping in and out of a standing suit, tick by tick. No Minecraft types, unit-tested. */
public final class WalkInSequence {

	/**
	 * SHUT closes a suit whose wearer went away halfway through. The Hulkbuster does not close behind its wearer: EXIT
	 * leaves it OPEN until they BOARD it again.
	 */
	public enum Phase {
		IDLE, ENTER, LEAVE, SHUT, EXIT, OPEN, BOARD;

		public boolean isEntering() {
			return this == ENTER || this == BOARD;
		}
	}

	/** Ticks the plates take to open, or to close; then those of the step itself. */
	public static final int PLATES = 14, STEP = 12;

	private WalkInSequence() {
	}

	public static int length(Phase phase) {
		return switch (phase) {
			case IDLE -> 0;
			case OPEN -> Integer.MAX_VALUE;
			case EXIT -> PLATES + STEP;
			case SHUT -> PLATES;
			case ENTER, LEAVE, BOARD -> 2 * PLATES + STEP;
		};
	}

	/** 0 closed, 1 wide open. */
	public static float open(Phase phase, float ticks) {
		return switch (phase) {
			case IDLE -> 0f;
			case SHUT -> clamp(1f - ticks / PLATES);
			case OPEN -> 1f;
			case EXIT -> clamp(ticks / PLATES);
			case BOARD -> clamp((length(phase) - ticks) / PLATES);
			case ENTER, LEAVE -> clamp(Math.min(ticks, length(phase) - ticks) / PLATES);
		};
	}

	/** 0 in front of the suit, 1 inside it. */
	public static float inside(Phase phase, float ticks) {
		float step = clamp((ticks - PLATES) / STEP);
		float smooth = step * step * (3f - 2f * step);
		return switch (phase) {
			case ENTER, BOARD -> smooth;
			case LEAVE, EXIT -> 1f - smooth;
			case IDLE, SHUT, OPEN -> 0f;
		};
	}

	private static float clamp(float v) {
		return Math.max(0f, Math.min(1f, v));
	}
}
