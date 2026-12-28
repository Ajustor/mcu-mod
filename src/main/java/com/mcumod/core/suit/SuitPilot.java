package com.mcumod.core.suit;

import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The speed of a suit that flies on its own, from one tick to the next: it never changes at once. No world here, unit-tested. */
public final class SuitPilot {

	/** Blocks a tick, at most: on its way, then around whom it fights. */
	public static final double CRUISE = 0.85, HUNT = 0.3;
	/** How much of that may come or go within a tick, and what it counts on to slow down in time. */
	public static final double PULL = 0.065, BRAKE = 0.04;
	/** As slow as it goes round the sharpest corner, and how much of the pull is left for it to turn with. */
	private static final double CORNER = 0.13, BEND = 0.055;

	private SuitPilot() {
	}

	/**
	 * What becomes of its speed within one tick.
	 *
	 * @param way the points it still has to go through, the last one is where it stops
	 * @param top blocks a tick
	 */
	public static Vec3 steer(Vec3 at, Vec3 speed, List<Vec3> way, double top) {
		if (way.isEmpty()) return towards(speed, Vec3.ZERO);
		double fast = Math.min(top, allowed(at, way, top)), ahead = 0.8 + 3.5 * speed.length();
		Vec3 wanted = ahead(at, way, ahead).subtract(at);
		return towards(speed, wanted.length() < 1.0E-4 ? Vec3.ZERO : wanted.normalize().scale(fast));
	}

	private static Vec3 towards(Vec3 speed, Vec3 wanted) {
		Vec3 change = wanted.subtract(speed);
		return change.length() <= PULL ? wanted : speed.add(change.normalize().scale(PULL));
	}

	/** Takes off the beginning of the way what is behind it. */
	public static void pass(Vec3 at, Vec3 speed, List<Vec3> way) {
		while (way.size() > 1 && (at.distanceTo(way.getFirst()) < 0.4 + speed.length() || at.subtract(way.getFirst()).dot(way.get(1).subtract(way.getFirst())) > 0 && at.distanceTo(way.getFirst()) < 3)) way.removeFirst();
	}

	/** The point that far along the way: aiming at it rounds the corners off. */
	private static Vec3 ahead(Vec3 at, List<Vec3> way, double far) {
		Vec3 from = at;
		for (Vec3 point : way) {
			double length = point.distanceTo(from);
			if (length >= far) return from.lerp(point, far / length);
			far -= length;
			from = point;
		}
		return from;
	}

	/** As fast as it may go now and still be slow enough at each corner, and stop at the end. */
	private static double allowed(Vec3 at, List<Vec3> way, double top) {
		double most = top, gone = 0;
		Vec3 from = at;
		for (int i = 0; i < way.size() && gone < 40; i++) {
			Vec3 point = way.get(i), in = point.subtract(from);
			gone += in.length();
			double there = 0;
			if (i + 1 < way.size()) {
				Vec3 out = way.get(i + 1).subtract(point);
				double turn = in.length() < 1.0E-3 || out.length() < 1.0E-3 ? 0 : Math.acos(Math.clamp(in.normalize().dot(out.normalize()), -1, 1));
				// What a circle that goes round as fast would let it do.
				there = turn < 0.02 ? top : Math.clamp(Math.sqrt(BEND * Math.min(1.5, (in.length() + out.length()) / 2) / turn), CORNER, Math.max(CORNER, top));
			}
			most = Math.min(most, Math.sqrt(there * there + 2 * BRAKE * gone));
			from = point;
		}
		return gone < 40 ? Math.min(most, gone * 0.3) : most;
	}

	/** Straight down onto its feet, the more slowly the nearer the ground is. */
	public static Vec3 land(Vec3 at, Vec3 speed, Vec3 spot) {
		Vec3 aside = new Vec3(spot.x - at.x, 0, spot.z - at.z).scale(0.18);
		if (aside.length() > 0.25) aside = aside.normalize().scale(0.25);
		return towards(speed, aside.add(0, -Math.clamp(0.05 + 0.11 * (at.y - spot.y), 0.05, 0.42), 0));
	}

	/** Another bit of the way round to that heading, in degrees. @param quick how much of it at once, 0 to 1 */
	public static float turn(float yaw, float wanted, float quick, float most) {
		return yaw + Mth.clamp(Mth.wrapDegrees(wanted - yaw) * quick, -most, most);
	}

	/** The heading of somebody who goes that way. */
	public static float heading(Vec3 way) {
		return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
	}
}
