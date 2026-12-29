package com.mcumod.client.gui.jarvis;

/**
 * A number a player is changing. It shows what they chose until the server has answered, and is not asked at every step of the mouse.
 * No game here, unit-tested.
 */
final class Setting {

	/** Ticks between two questions, and those after which the server is not going to answer. */
	static final int REST = 4, PATIENCE = 40;
	/** Nothing to ask. */
	static final int NOTHING = -1;

	private int chosen = NOTHING, rest, patience;
	private boolean unasked;

	void choose(int value) {
		if (value == chosen) return;
		chosen = value;
		unasked = true;
	}

	/** @param real as the server has it */
	int shown(int real) {
		return chosen == NOTHING ? real : chosen;
	}

	/** At each tick. @return what to ask now, or {@link #NOTHING} */
	int tick() {
		if (rest > 0) rest--;
		if (unasked && rest == 0) {
			rest = REST;
			patience = PATIENCE;
			return ask();
		}
		if (!unasked && chosen != NOTHING && --patience <= 0) chosen = NOTHING;
		return NOTHING;
	}

	/** What was not asked yet, without waiting any longer: or {@link #NOTHING}. */
	int ask() {
		if (!unasked) return NOTHING;
		unasked = false;
		return chosen;
	}

	void answered() {
		if (!unasked) chosen = NOTHING;
	}
}
