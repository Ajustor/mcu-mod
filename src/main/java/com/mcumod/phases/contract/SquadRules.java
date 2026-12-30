package com.mcumod.phases.contract;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.side.SideRules;

/** What a side does about somebody who left it for the other: once, and not at once. No game class in here. */
public final class SquadRules {

	public static final int COUNT = 4;
	/** Ticks before they come, at least and at most; and how long they stay. */
	public static final int SOONEST = 1200, LATEST = 3600, STAYS = 6000;

	private SquadRules() {
	}

	/** Leaving for nobody's side is no betrayal, nor is coming from there. */
	public static boolean betrays(Side before, Side after) {
		return SideRules.areFoes(before, after);
	}

	/** @param luck 0 to 1 */
	public static long due(long now, double luck) {
		return now + SOONEST + Math.round((LATEST - SOONEST) * Math.clamp(luck, 0, 1));
	}

	/** Whether that one is still a traitor to them: they may have come back, or have been cast out since. */
	public static boolean isWanted(Side by, Side now) {
		return SideRules.areFoes(by, now);
	}
}
