package com.mcumod.phases.phase3.space;

import net.minecraft.world.phys.Vec3;

/**
 * How fast a ship was going when it was told that it leaves for another world. The game takes everyone out first and changes worlds after that:
 * a ship without a pilot stops at its next tick, however few there are between the two.
 */
public final class ShipDeparture {

	/** Ticks after which it did not leave after all: all of it is said at once, only the network can put something in between. */
	public static final int LASTS = 100;

	private static final int NONE = -1;

	private int ship = NONE, ticks;
	private Vec3 speed = Vec3.ZERO;

	/** Whatever was announced before is over. */
	public void announce(int ship, Vec3 speed) {
		this.ship = ship;
		this.speed = speed;
		ticks = 0;
	}

	public boolean isPending() {
		return ship != NONE;
	}

	public boolean isPending(int ship) {
		return isPending() && this.ship == ship;
	}

	/** @return true when it has just been given up */
	public boolean tick() {
		if (!isPending() || ++ticks < LASTS) return false;
		forget();
		return true;
	}

	/** Once: whoever asks again, or for another ship, gets nothing. */
	public Vec3 take(int ship) {
		if (!isPending(ship)) return null;
		Vec3 then = speed;
		forget();
		return then;
	}

	public void forget() {
		ship = NONE;
		speed = Vec3.ZERO;
	}
}
