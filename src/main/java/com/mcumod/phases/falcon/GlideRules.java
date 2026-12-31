package com.mcumod.phases.falcon;

import net.minecraft.world.phys.Vec3;

/** How the wings of the Falcon fly, one tick after the other: they turn at once where one looks, and only carry whoever goes somewhere. */
public final class GlideRules {

	/** Blocks a tick with the engines on, and what a dive adds: over any suit that only sprints but the two made to race, under any suit that is pushed. */
	public static final double PUSHED = 2.1, DIVES = 0.5, FASTEST = PUSHED + DIVES;
	/** Share of a turn made each tick, and the same crouching for whoever has learnt to turn on a wing tip. */
	private static final double TURN = 0.35, TIGHT = 0.75;
	private static final double PULL = 0.045, AIR = 0.011, BRAKE = 0.88, GATHERS = 0.09, CLIMBS = 0.25;
	/** Slower than that they no longer carry all of whoever hangs from them. */
	private static final double STALL = 0.65, SINKS = 0.3, SETTLES = 0.035;

	/** The reserve, out of a hundred: each tick with the engines on, and on the ground. Forty seconds, and ten. */
	public static final float BURNS = 0.125f, REFILLS = 0.5f;
	/** What it takes to leave the ground. */
	public static final float LEAP = 4f;

	/** For that many ticks they go on carrying one up, wherever one looks. */
	public static final int RISES = 9;
	private static final double STEEP = 1.1;

	private GlideRules() {
	}

	/**
	 * @param look  one long
	 * @param push  the engines are on
	 * @param brake they crouch
	 * @param tight and that turns them round instead
	 */
	public static Vec3 step(Vec3 speed, Vec3 look, boolean push, boolean brake, boolean tight) {
		double pace = speed.length();
		Vec3 way = pace < 1.0E-3 ? look : speed.scale(1 / pace).lerp(look, tight && brake ? TIGHT : TURN);
		way = way.lengthSqr() < 0.01 ? look : way.normalize(); // right behind: there is no side to turn by
		if (push) {
			double full = PUSHED + (way.y < 0 ? -way.y * DIVES : -way.y * PUSHED * CLIMBS);
			pace += (full - pace) * GATHERS;
		} else {
			pace += -way.y * PULL - pace * pace * AIR;
		}
		if (brake && !tight) pace *= BRAKE;
		pace = Math.clamp(pace, 0, FASTEST);
		double carried = Math.min(1, pace / STALL);
		return way.scale(pace).add(0, -(1 - carried) * SINKS - (push ? 0 : SETTLES), 0);
	}

	/** What they are at once the wings have just opened: up, and a little ahead. */
	public static Vec3 leap(Vec3 speed, Vec3 look) {
		return new Vec3(speed.x + look.x * 0.55, Math.max(speed.y, 0) + 0.75 + Math.max(0, look.y) * 0.35, speed.z + look.z * 0.55);
	}

	/** Where they go while they rise. */
	public static Vec3 rising(Vec3 look) {
		return new Vec3(look.x, Math.max(look.y, STEEP), look.z).normalize();
	}

	/** @param saved share of it that is not burnt */
	public static float reserve(float left, boolean push, boolean ground, float saved) {
		if (push) left -= BURNS * (1 - saved);
		else if (ground) left += REFILLS;
		return Math.clamp(left, 0f, 100f);
	}
}
