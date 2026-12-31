package com.mcumod.phases.contract;

import java.util.UUID;

/** Who has the crate, and who comes after them. No game class in here. */
public final class Haul {

	/** Guards that close hear whoever takes it. */
	public static final double HEARD = 12;
	/** The place to bring it to is that far from where it was. */
	public static final double NEAR = 120, FAR = 200;
	/** Those who come after it: so many times, the first after that many ticks on somebody's back, the second after that many. */
	public static final int GROUPS = 2, FIRST = 200, SECOND = 900;
	/** Ticks before somebody who has just put it down may take it again: their button is still down. */
	private static final int REST = 20;
	/** What it takes from the pace of whoever carries it. */
	public static final double SLOWS = 0.15;

	private UUID carrier, last;
	private boolean taken, brought;
	private long down;
	private int carried;

	public Haul() {
	}

	/** Nobody has it after a world was closed: whoever did has left. */
	public Haul(boolean taken, int carried) {
		this.taken = taken;
		this.carried = carried;
	}

	/** @return false when it is not to be had: somebody has it, or put it down a moment ago */
	public boolean take(UUID by, long now) {
		if (carrier != null || brought || by.equals(last) && now - down < REST) return false;
		carrier = by;
		return taken = true;
	}

	/** On the ground again. */
	public void drop(long now) {
		last = carrier;
		carrier = null;
		down = now;
	}

	/** One tick on somebody's back. */
	public void carry() {
		if (carrier != null) carried++;
	}

	public void bring() {
		carrier = null;
		brought = true;
	}

	/** Null while it lies on the ground. */
	public UUID carrier() {
		return carrier;
	}

	/** Whether anybody ever had it. */
	public boolean isTaken() {
		return taken;
	}

	public boolean isBrought() {
		return brought;
	}

	public int carried() {
		return carried;
	}

	/** How many groups are after it by now. @param left how much of the way is left, 0 to 1 */
	public int groups(double left) {
		return carried < FIRST ? 0 : carried >= SECOND || left < 0.5 ? GROUPS : 1;
	}
}
