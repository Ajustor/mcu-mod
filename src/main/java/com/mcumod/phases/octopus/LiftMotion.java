package com.mcumod.phases.octopus;

import com.mcumod.phases.octopus.LiftRules.Support;

/**
 * How somebody the arms carry goes up and down: whoever owns that body says once a tick what they want and gets their speed. Never sudden: they
 * keep their height over the ground around, not over each stone. No Minecraft types, unit-tested.
 */
public final class LiftMotion {

	/** Blocks over the ground when they stand up. */
	static final double STARTS = 2;
	/** Blocks a tick: asked for with a key; up at most, down at most; along a wall; without anything to hold on to; and put down. */
	private static final double ASKED = 0.2, UP = 0.25, DOWN = 0.24, CLIMB = 0.2, SINKS = 0.15, LANDS = 0.2;
	/** How much a speed changes in a tick, and out of a fall. */
	private static final double EASE = 0.05, CATCH = 0.16;
	/** Share of the way to where they should be that is done in a tick, and of what the ground changes. */
	private static final double GAIN = 0.2, FOLLOWS = 0.1;

	/** What is wanted this tick. */
	public record Wish(boolean up, boolean down, boolean lands, boolean pushes, boolean bumped) {
	}

	/** Known since they are carried; along a wall; and on the ground the tick before. */
	private boolean known, climbs, stood;
	/** Over the ground; where the ground is, taken slowly; and how fast. */
	private double height, ground, speed;

	/** Everything begins again. */
	public void forget() {
		known = climbs = false;
		height = ground = speed = 0;
	}

	public boolean climbs() {
		return climbs;
	}

	/**
	 * @param y       of the feet
	 * @param falls   the speed they have when they are first carried
	 * @param around  what there is for the claws
	 * @param highest how high they may be carried
	 * @return how far up this tick, down when it is negative
	 */
	public double step(double y, double falls, Support around, double highest, Wish wish) {
		if (!known) {
			known = true;
			speed = Math.clamp(falls, -1.5, 0.5);
			stood = around.stands();
			ground = stood ? around.mean() : y;
			height = Math.clamp(y - ground, Math.min(STARTS, highest), highest);
		}
		if (around.stands()) ground += Math.clamp((around.mean() - ground) * FOLLOWS, -DOWN, UP);
		double target;
		boolean stands = around.stands() && y <= around.limit(highest) + 0.6;
		boolean stood = this.stood;
		this.stood = false;
		if (wish.lands) {
			climbs = false;
			target = -LANDS;
		} else if (around.wall() && (!stands || wish.pushes || y > around.limit(highest) - 0.3 && (wish.up || climbs))) {
			climbs = true;
			target = wish.up || wish.pushes && !wish.down ? CLIMB : wish.down ? -CLIMB : 0;
			height = Math.clamp(y - ground, LiftRules.LOWEST, highest);
		} else if (stands) {
			climbs = false;
			this.stood = true;
			if (!stood) { // over the top of a wall, or down from somewhere: another ground, and they are as high over it as they are
				ground = around.mean();
				height = Math.clamp(y - ground, LiftRules.LOWEST, highest);
			}
			if (wish.up) height += ASKED;
			if (wish.down) height -= ASKED;
			height = Math.clamp(height, LiftRules.LOWEST, highest);
			if (wish.up) height = Math.min(height, y - ground + 1.6); // not further ahead of the body than it can stop
			if (wish.down) height = Math.max(height, Math.max(LiftRules.LOWEST, y - ground - 1.6));
			double wanted = Math.min(Math.max(ground + height, around.under() + LiftRules.LOWEST), around.limit(highest));
			target = Math.clamp((wanted - y) * GAIN, -DOWN, UP);
		} else {
			climbs = false;
			target = -SINKS;
		}
		speed += Math.clamp(target - speed, -EASE, speed < -DOWN - EASE ? CATCH : EASE);
		if (wish.bumped && speed > 0) { // a ceiling
			speed = 0;
			height = Math.clamp(y - ground, LiftRules.LOWEST, highest);
		}
		return speed;
	}
}
