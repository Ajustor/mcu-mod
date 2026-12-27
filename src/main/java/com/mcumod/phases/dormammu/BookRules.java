package com.mcumod.phases.dormammu;

/** The figures of the two powers of the Book of Cagliostro. No game class in here. */
public final class BookRules {

	/** Of the mystic arts, for each of them. */
	public static final int REWIND_LEVEL = 10, LOOP_LEVEL = 12;
	/** Ticks one goes back, and between two that are remembered. */
	public static final int BACK = 100, EVERY = 4;
	/** Ticks of one turn of the short loop, and how many turns. */
	public static final int TURN = 100, TURNS = 3;
	public static final float REWIND_MANA = 70, LOOP_MANA = 130;
	public static final int REWIND_REST = 500, LOOP_REST = 1800;

	/** Ticks it takes to read, between two pages, and before it says again what it has just said: the key may still be held. */
	public static final int READS = 60, PAGE = 12, SAID = 80;

	private BookRules() {
	}

	/** Whether one is taken back to the start at that tick of the loop. */
	public static boolean turns(long into) {
		return into > 0 && into % TURN == 0 && into <= (long) TURN * TURNS;
	}

	public static boolean isOver(long into) {
		return into >= (long) TURN * TURNS;
	}

	/** Health somebody is given back: what they had then, never more than they can have, never none. */
	public static float health(float then, float most) {
		return Math.clamp(then, 1f, Math.max(1f, most));
	}
}
