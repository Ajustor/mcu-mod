package com.mcumod.phases.multiverse;

/** What the machine that opens the way to the other universes costs, and where it leads. Pure. */
public final class BreacherRules {

	/** In FE: to open, then each tick it stays so, and what it holds. */
	public static final long OPENING = 300_000, UPKEEP = 160, CAPACITY = 400_000;
	/** It hums for that long first, and gives up after this one. */
	public static final int SPINS = 60, GIVES_UP = 600;

	private BreacherRules() {
	}

	/** A universe it can lead to from there, the one wished for if possible. */
	public static int aim(int here, int wish) {
		return wish >= 0 && wish < UniverseRules.COUNT && wish != here ? wish : next(here, here);
	}

	/** The following one. */
	public static int next(int here, int aim) {
		int next = (aim + 1) % UniverseRules.COUNT;
		return next == here ? (next + 1) % UniverseRules.COUNT : next;
	}

	public static boolean canOpen(long stored) {
		return stored >= OPENING;
	}
}
