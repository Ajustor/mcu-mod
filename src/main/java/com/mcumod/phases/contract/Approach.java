package com.mcumod.phases.contract;

/** Somebody on their way to a place, and whether they still get anywhere: a cave or the foot of a cliff may be the end of the only way they know. No game class in here. */
final class Approach {

	/** For how many ticks they may get no nearer, and what counts as nearer. */
	static final int PATIENCE = 200;
	private static final double STEP = 2;

	private double nearest = Double.MAX_VALUE;
	private long since;

	/** One look at them. @param away how far they are @param busy whether something else than the way keeps them there @return whether they are stuck; they are given as long again from then on */
	boolean isStuck(double away, boolean busy, long now) {
		if (busy || away <= nearest - STEP) {
			nearest = Math.min(nearest, away);
			since = now;
			return false;
		}
		if (now - since < PATIENCE) return false;
		nearest = Double.MAX_VALUE;
		since = now;
		return true;
	}
}
