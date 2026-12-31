package com.mcumod.phases.phase3.morag;

/**
 * The tide of Morag, from the game time alone, so that it is the same for everybody and needs no saving. The sea is high most of the
 * time; then it draws back a layer at a time, stays low, and comes back the same way.
 */
public final class Tide {

	/** First height above the water when it is high, how many layers it loses, and the same height when it is low. */
	public static final int HIGH = 64, LAYERS = 12, LOW = HIGH - LAYERS;
	/** In ticks: a layer of water, ten minutes high, five low, and how long before the water comes back it is heard. */
	public static final int PACE = 140, HIGH_FOR = 12000, LOW_FOR = 6000, WARNING = 400;
	public static final int TURNS = LAYERS * PACE, PERIOD = HIGH_FOR + TURNS + LOW_FOR + TURNS;
	/** When each of these begins, in a period. */
	public static final int EBB_AT = HIGH_FOR, LOW_AT = EBB_AT + TURNS, FLOOD_AT = LOW_AT + LOW_FOR;

	public enum Phase {
		HIGH, EBB, LOW, FLOOD
	}

	private Tide() {
	}

	/** How far that is into its period. */
	public static int into(long time) {
		return (int) Math.floorMod(time, (long) PERIOD);
	}

	public static Phase phase(long time) {
		int t = into(time);
		return t < EBB_AT ? Phase.HIGH : t < LOW_AT ? Phase.EBB : t < FLOOD_AT ? Phase.LOW : Phase.FLOOD;
	}

	/** First height above the water. A layer goes, or comes, during the {@link #PACE} ticks that follow the change. */
	public static int surface(long time) {
		int t = into(time);
		return switch (phase(time)) {
			case HIGH -> HIGH;
			case EBB -> HIGH - 1 - (t - EBB_AT) / PACE;
			case LOW -> LOW;
			case FLOOD -> LOW + 1 + (t - FLOOD_AT) / PACE;
		};
	}

	/** Ticks until the sea begins to move the other way: to draw back if it is high or rising, to come back otherwise. */
	public static int untilTurn(long time) {
		int t = into(time);
		return t < EBB_AT ? EBB_AT - t : t < FLOOD_AT ? FLOOD_AT - t : PERIOD - t + EBB_AT;
	}
}
