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
		return canAim(here, wish) ? wish : next(here, here);
	}

	/** The following one. */
	public static int next(int here, int aim) {
		int next = (aim + 1) % UniverseRules.COUNT;
		return next == here ? (next + 1) % UniverseRules.COUNT : next;
	}

	/** Whether that one can be chosen from there. */
	public static boolean canAim(int here, int wish) {
		return wish >= 0 && wish < UniverseRules.COUNT && wish != here;
	}

	/** How long that holds without any more current; of what opening would leave, unless it is open. */
	public static long seconds(long stored, boolean open) {
		return Math.max(0, open ? stored : stored - OPENING) / UPKEEP / 20;
	}

	public static boolean canOpen(long stored) {
		return stored >= OPENING;
	}
}
