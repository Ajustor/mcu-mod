package com.mcumod.phases.symbiote;

/** How much of a symbiote is seen of whoever it lives on. */
public enum SymbioteForm {
	/** Under the skin. */
	HIDDEN,
	/** Over them for a moment, because it wants to: their keys are still theirs. */
	SHOWING,
	/** Called out: it has the keys until it goes back in. */
	OUT;

	private static final SymbioteForm[] ALL = values();

	public boolean isSeen() {
		return this != HIDDEN;
	}

	static SymbioteForm byOrdinal(int i) {
		return ALL[Math.floorMod(i, ALL.length)];
	}
}
