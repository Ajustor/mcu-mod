package com.mcumod.phases.stark.station;

import com.mcumod.phases.stark.StarkPower;

/** What it takes to repair a suit in its station, and how fast that goes: every number of it is here. No Minecraft in it. */
public final class RepairRules {

	/** FE for a piece that was about to break. With {@link #RATE}, a whole suit takes a minute alone, and two on a palladium reactor that also charges it. */
	static final long PIECE = 12_000;
	/** FE each tick at most, whatever comes in: a better generator charges faster, it does not weld faster. */
	static final long RATE = 40;
	/** A piece that was about to break takes one ingot out of so many in its recipe. */
	static final int METAL = 3;
	/** An ingot, as the station counts what is left of the last one. */
	static final int INGOT = 100_000;
	/** Part of its charge below which the battery comes first. */
	public static final float CHARGE_FIRST = StarkPower.SUIT_LOW;
	/** Ticks between two looks in the chests when there was nothing in them, and between two words about it. */
	static final int LOOK = 20;

	/** What the station does about the wear of the suit that is in it. */
	public enum State {
		/** There is none, or no suit. */
		NOTHING,
		REPAIRING,
		/** No ingot in reach. */
		NO_METAL,
		NO_CURRENT,
		/** Its battery is low: that comes first. */
		CHARGES
	}

	/** Where the current of one tick goes. */
	record Share(long battery, long repair) {
	}

	private RepairRules() {
	}

	/** For a piece that was about to break. @param inRecipe how many it is made of, 0 when that is not known */
	static int ingots(int inRecipe) {
		return Math.max(1, Math.round(inRecipe / (float) METAL));
	}

	/** Out of {@link #INGOT}, for one point of wear: never more in all than {@link #ingots} says. @param durability of the piece */
	static int metal(int ingots, int durability) {
		return Math.max(1, ingots * INGOT / durability);
	}

	/** In FE, for one point of wear. */
	static long current(int durability) {
		return Math.max(1, Math.round(PIECE / (double) durability));
	}

	static State state(boolean worn, boolean metal, boolean current, boolean low) {
		return !worn ? State.NOTHING : !metal ? State.NO_METAL : !current ? State.NO_CURRENT : low ? State.CHARGES : State.REPAIRING;
	}

	/**
	 * The battery first when it is low; half each otherwise, and what one does not take is for the other.
	 *
	 * @param stored in the station
	 * @param room   what the battery can still take
	 * @param wanted for the repair: 0 when it cannot go on, and then the battery has it all
	 */
	static Share share(long stored, long room, boolean low, long wanted) {
		long battery = Math.min(Math.min(StarkPower.STATION_RATE, stored), room);
		if (low || wanted <= 0) return new Share(battery, 0);
		long repair = Math.min(Math.min(RATE, wanted), Math.max((stored + 1) / 2, stored - battery));
		return new Share(Math.min(battery, stored - repair), repair);
	}
}
