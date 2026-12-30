package com.mcumod.phases.phase3.ability;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A body at the end of a line. Pure arithmetic, one step per tick. */
public final class WebSwing {

	/** Blocks per tick. The server questions moves of ten. */
	private static final double FASTEST = 1.7;
	private static final double DRAG = 0.996, PUSH = 0.018;
	/** Blocks a tick, at least, that a line shot from far away brings one closer. */
	private static final double REELS = 0.15;

	private WebSwing() {
	}

	/** What hangs from the line: raised hands. */
	public static Vec3 hands(Player player) {
		return player.position().add(0, player.getBbHeight() * 0.95, 0);
	}

	/** Whether somebody that far from where their web sticks can still be hanging from it, or has been taken elsewhere. */
	static boolean holds(double away, double length, int tick) {
		// It may be shorter than the way it was shot, and pulls one in little by little.
		return away <= Math.max(length, SpiderAbilities.SWING_RANGE - tick * REELS) + 16;
	}

	/**
	 * @param to    from the hands to the anchor
	 * @param push  way the player wants to go, level; zero for none
	 * @return the speed for this tick
	 */
	public static Vec3 step(Vec3 speed, Vec3 to, double length, Vec3 push) {
		Vec3 v = speed.scale(DRAG).add(push.scale(PUSH));
		double distance = to.length();
		if (distance > length && distance > 1.0e-3) {
			Vec3 up = to.scale(1 / distance);
			double away = v.dot(up);
			if (away < 0) v = v.subtract(up.scale(away)); // the line does not stretch
			v = v.add(up.scale(Math.min(0.22, (distance - length) * 0.15)));
		}
		return v.length() > FASTEST ? v.normalize().scale(FASTEST) : v;
	}
}
