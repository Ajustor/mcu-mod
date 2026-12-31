package com.mcumod.phases.invasion.entity;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.phys.Vec3;

/** How the big things of the Chitauri move: never on the spot, always along a curve. Nothing of the world in here. */
public final class Flight {

	private Flight() {
	}

	/**
	 * The next velocity of something that turns towards {@code to}, by {@code turn} radians at most.
	 *
	 * @param velocity where it goes now; anything but still
	 */
	public static Vec3 steer(Vec3 velocity, Vec3 to, double speed, double turn) {
		if (to.lengthSqr() < 1.0e-6) return velocity.lengthSqr() < 1.0e-6 ? Vec3.ZERO : velocity.normalize().scale(speed);
		Vec3 wanted = to.normalize();
		if (velocity.lengthSqr() < 1.0e-6) return wanted.scale(speed);
		Vec3 now = velocity.normalize();
		double angle = Math.acos(Math.clamp(now.dot(wanted), -1, 1));
		if (angle <= turn) return wanted.scale(speed);
		// Right behind: any side will do, but not a flip.
		Vec3 aside = wanted.subtract(now.scale(now.dot(wanted)));
		if (aside.lengthSqr() < 1.0e-6) aside = Math.abs(now.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(-now.z, 0, now.x);
		return now.scale(Math.cos(turn)).add(aside.normalize().scale(Math.sin(turn))).scale(speed);
	}

	/**
	 * Where it is a tick later when it goes that way and over all that stands there: it begins to climb as late as it still can, and rises on the spot
	 * along a wall it has turned to too late.
	 *
	 * @param ground how high the ground is at that place @param clear blocks kept above it @param climb blocks it rises by in a tick, at most
	 * @param ahead ticks it looks ahead
	 */
	public static Vec3 over(ToDoubleFunction<Vec3> ground, Vec3 from, Vec3 way, double clear, double climb, int ahead) {
		Vec3 next = from.add(way);
		double floor = ground.applyAsDouble(next);
		for (int i = 1; i <= ahead; i++) floor = Math.max(floor, ground.applyAsDouble(next.add(way.scale(i))) - climb * (i - 1));
		if (next.y < floor + clear) next = new Vec3(next.x, Math.min(floor + clear, next.y + climb), next.z);
		return next.y < ground.applyAsDouble(next) ? from.add(0, climb, 0) : next;
	}

	public static float yaw(Vec3 way) {
		return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
	}

	public static float pitch(Vec3 way) {
		return (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
	}

	/** The way something long has come, for the rest of its body to follow. */
	public static final class Trail {
		private final Deque<Vec3> points = new ArrayDeque<>();
		private final double length;
		private Vec3 behind = new Vec3(0, 0, -1);

		public Trail(double length) {
			this.length = length;
		}

		/** Straight behind it. */
		public void reset(Vec3 head, Vec3 ahead) {
			points.clear();
			points.add(head);
			behind = ahead.lengthSqr() < 1.0e-6 ? new Vec3(0, 0, -1) : ahead.normalize().reverse();
		}

		public boolean isEmpty() {
			return points.isEmpty();
		}

		public void push(Vec3 head) {
			if (points.isEmpty()) {
				reset(head, Vec3.ZERO);
				return;
			}
			if (points.peekFirst().distanceToSqr(head) < 1.0e-6) return;
			points.addFirst(head);
			// What is further than the tail is of no use, but what the tail is on is.
			double all = 0;
			Vec3 last = null;
			for (Iterator<Vec3> i = points.iterator(); i.hasNext(); ) {
				Vec3 point = i.next();
				if (all > length) i.remove();
				else if (last != null) {
					all += last.distanceTo(point);
					behind = point.subtract(last).normalize();
				}
				last = point;
			}
		}

		/** The point that far behind the head, along the way it came. */
		public Vec3 at(double back) {
			Vec3 last = null;
			for (Vec3 point : points) {
				if (last != null) {
					double step = last.distanceTo(point);
					if (back <= step) return step < 1.0e-6 ? point : last.lerp(point, back / step);
					back -= step;
				}
				last = point;
			}
			return last == null ? Vec3.ZERO : last.add(behind.scale(back));
		}
	}
}
