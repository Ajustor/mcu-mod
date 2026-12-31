package com.mcumod.phases.phase3.svartalfheim;

/** What the altar of the Aether answers to whoever puts a hand on it. No game class here. */
final class AetherRules {

	enum Answer {
		/** It is somewhere else in this world already. */
		GONE,
		/** Somebody stands before it. */
		GUARDED,
		/** They would burn: they are told, and may take it all the same, crouching. */
		WARNED,
		BARE,
		/** Straight into the orb they brought. */
		SEALED
	}

	private AetherRules() {
	}

	/** @param creative whoever builds takes as many as they like, whatever stands there */
	static Answer answer(boolean found, boolean guarded, boolean creative, boolean orb, boolean crouches) {
		if (found && !creative) return Answer.GONE;
		if (guarded && !creative) return Answer.GUARDED;
		return orb ? Answer.SEALED : crouches || creative ? Answer.BARE : Answer.WARNED;
	}
}
