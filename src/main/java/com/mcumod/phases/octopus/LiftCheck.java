package com.mcumod.phases.octopus;

import com.mcumod.phases.octopus.LiftRules.Support;

/**
 * Whether somebody who moves themselves does what arms can do: a claw on something, or on the way down, and no faster than one walks. Late
 * packets and knocks are forgiven, flying is not. No Minecraft types, unit-tested.
 */
public final class LiftCheck {

	/** Blocks they may be over what is allowed, for what the server has not heard of yet. */
	public static final double SLACK = 0.9;
	/** Ticks in the air without going down. */
	private static final int HANGS = 30;
	/** Ticks over which a pace is measured, and blocks one may do meanwhile: a little more than somebody who sprints; and who goes straight up. */
	private static final int WHILE = 20;
	private static final double FAR = 9, UP = 7;
	/** Further than that in one tick is no pace: somebody was sent there. */
	private static final double ELSEWHERE = 6;

	private boolean known;
	private double x, y, z, far, up;
	private int hangs, ticks;

	public void forget() {
		known = false;
		far = up = 0;
		hangs = ticks = 0;
	}

	/** Once a tick. False when no arm does that. */
	public boolean tick(double x, double y, double z, Support around, double highest) {
		double dx = x - this.x, dy = y - this.y, dz = z - this.z;
		boolean fresh = !known || Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > ELSEWHERE;
		this.x = x;
		this.y = y;
		this.z = z;
		known = true;
		if (fresh) {
			far = up = 0;
			hangs = ticks = 0;
			return true;
		}
		boolean held = around.wall() || around.stands() && y <= around.limit(highest) + SLACK;
		hangs = held || dy < -0.05 ? Math.max(0, hangs - 2) : hangs + 1;
		far += Math.sqrt(dx * dx + dz * dz);
		up += Math.max(0, dy);
		boolean fine = hangs <= HANGS && far <= FAR && up <= UP;
		if (++ticks >= WHILE) {
			ticks = 0;
			far = up = 0;
		}
		return fine;
	}
}
