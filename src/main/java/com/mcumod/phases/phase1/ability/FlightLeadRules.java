package com.mcumod.phases.phase1.ability;

import java.util.ArrayList;
import java.util.List;

/** Which land somebody who goes that fast needs next. */
final class FlightLeadRules {

	/** Chunks on each side of the way. */
	static final int WIDE = 2;
	/** Blocks a tick: below that the game keeps up by itself. */
	private static final double FAST = 1.5;
	/** Farther than this nobody looks, whatever they set. */
	private static final int MOST = 16;

	private FlightLeadRules() {
	}

	/** In chunks from where they are, the nearest first: the middles of squares that touch, up to where one sees. */
	static List<int[]> ahead(double vx, double vz, int sight) {
		double speed = Math.hypot(vx, vz);
		List<int[]> all = new ArrayList<>();
		if (speed < FAST) return all;
		int far = Math.min(MOST, sight), step = 2 * WIDE;
		for (int at = WIDE + 1; at - WIDE <= far; at += step) all.add(new int[] {(int) Math.round(vx / speed * at), (int) Math.round(vz / speed * at)});
		return all;
	}
}
