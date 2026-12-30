package com.mcumod.phases.contract;

import java.util.UUID;

/** Bringing somebody back alive. No game class in here. */
public final class Captivity {

	/** Ticks to untie them. */
	public static final int BONDS = 60;
	/** The place to bring them to is that far from where they were held. */
	public static final double NEAR = 100, FAR = 160;
	/** From there on they are brought up from behind, if nobody sees it; and from there on, somebody has to go back for them. */
	public static final double BEHIND = 26, LEFT = 56;
	/** For how long an enemy keeps to one choice. */
	private static final int MIND = 160;

	private Captivity() {
	}

	/** Whether that enemy is after them at that time: half of them at any time, and each of them half of the time. */
	public static boolean isAfterThem(UUID enemy, long time) {
		long turn = Math.floorDiv(time + Math.floorMod(enemy.getMostSignificantBits(), (long) MIND), (long) MIND);
		return (Long.bitCount(enemy.getLeastSignificantBits() ^ turn * 0x9E3779B97F4A7C15L) & 1) == 0;
	}
}
