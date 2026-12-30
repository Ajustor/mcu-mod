package com.mcumod.gametest;

import com.mcumod.McuMod;
import java.util.Arrays;

/**
 * What somebody who chooses his attacks by chance has drawn while a scene waits for one of them. His draws are what is counted, not the time they take:
 * so many never go by without the one that is waited for. One who no longer strikes at all is another matter, and ends it.
 */
final class Draws {
	private static final int QUIET = 600;

	private final int most;
	/** What he does without having chosen it: resting, coming, the second half of an attack. */
	private final int[] others;
	private int was, drawn, quiet, looks;

	Draws(int most, int before, int... others) {
		this.most = most;
		this.others = others;
		was = before;
	}

	/** To be asked at every tick. @return whether there is still something to wait for */
	boolean goOn(int now) {
		looks++;
		quiet++;
		if (now != was && now >= 0 && Arrays.stream(others).noneMatch(other -> other == now)) {
			drawn++;
			quiet = 0;
		}
		was = now;
		if (drawn <= most && quiet <= QUIET) return true;
		McuMod.LOGGER.info("[check] note: {} draws in {} ticks, the last {} ticks ago; now {}", drawn, looks, quiet, now < 0 ? "nobody is there" : now);
		return false;
	}
}
