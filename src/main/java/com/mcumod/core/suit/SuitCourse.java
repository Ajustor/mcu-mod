package com.mcumod.core.suit;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A way through the air for a whole suit or for its parts, block by block and then straight wherever it can be. No world here, unit-tested. */
public final class SuitCourse {

	/** Whether there is nothing in that block to run into, to drown or to burn in. Land that is not there is not free either. */
	@FunctionalInterface
	public interface Air {
		boolean isFree(int x, int y, int z);
	}

	/**
	 * What has to go through.
	 *
	 * @param half of its width
	 * @param tall two blocks at most
	 */
	public record Body(double half, double tall) {

		public static final Body WHOLE = new Body(0.42, 1.95), PART = new Body(0.3, 0.6);

		/** Its feet, when it is in the middle of that block and of those it needs above. */
		public Vec3 in(int x, int y, int z) {
			return new Vec3(x + 0.5, y + (Math.ceil(tall) - tall) / 2, z + 0.5);
		}
	}

	/** @param points for the feet, one after the other, without where it starts; there: false when the last one is only as near as it gets */
	public record Way(List<Vec3> points, boolean there) {

		public boolean isStraight() {
			return there && points.size() == 1;
		}

		public double length(Vec3 from) {
			double all = 0;
			for (Vec3 point : points) {
				all += point.distanceTo(from);
				from = point;
			}
			return all;
		}
	}

	private static final class Step {
		final int x, y, z;
		Step before;
		double cost, guess;
		boolean done;

		Step(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	/** Blocks looked at more than once are only asked for once. */
	private static final class Known implements Air {
		private final Air air;
		private final Long2ByteOpenHashMap seen = new Long2ByteOpenHashMap();

		Known(Air air) {
			this.air = air;
			seen.defaultReturnValue((byte) -1);
		}

		@Override
		public boolean isFree(int x, int y, int z) {
			long key = BlockPos.asLong(x, y, z);
			byte known = seen.get(key);
			if (known < 0) seen.put(key, known = (byte) (air.isFree(x, y, z) ? 1 : 0));
			return known == 1;
		}
	}

	/** Each block of detour is worth a little more than a block nearer: far fewer of them to look at, for a way hardly longer. */
	private static final double EAGER = 1.15;
	/** Points further along the way that are tried for a straight line. */
	private static final int AHEAD = 40;

	private SuitCourse() {
	}

	/** Nothing in the way of a body whose feet are there. */
	public static boolean fits(Air air, Body body, Vec3 feet) {
		int top = Mth.floor(feet.y + body.tall - 1.0E-4);
		for (int x = Mth.floor(feet.x - body.half); x <= Mth.floor(feet.x + body.half); x++) {
			for (int z = Mth.floor(feet.z - body.half); z <= Mth.floor(feet.z + body.half); z++) {
				for (int y = Mth.floor(feet.y + 1.0E-4); y <= top; y++) if (!air.isFree(x, y, z)) return false;
			}
		}
		return true;
	}

	/** Nor all along that line. */
	public static boolean isClear(Air air, Body body, Vec3 from, Vec3 to) {
		int steps = Math.max(1, Mth.ceil(from.distanceTo(to) / 0.2));
		for (int i = 1; i <= steps; i++) if (!fits(air, body, from.lerp(to, i / (double) steps))) return false;
		return true;
	}

	/**
	 * The shortest way there, or to the nearest place it can get to.
	 *
	 * @param from feet; a body that is in something already may leave it
	 * @param most blocks to look at
	 */
	public static Way find(Air air, Body body, Vec3 from, Vec3 to, int most) {
		Known known = new Known(air);
		boolean fits = fits(known, body, to);
		if (fits && isClear(known, body, from, to)) return new Way(List.of(to), true);
		Way way = search(known, body, from, to, fits, most);
		if (!way.there && fits && fits(known, body, from)) {
			// Whatever has only one door is quickly left, and hard to get into.
			Way back = search(known, body, to, from, true, most);
			if (back.there) {
				List<Vec3> points = new ArrayList<>(back.points.reversed());
				points.removeFirst();
				points.add(to);
				way = new Way(points, true);
			}
		}
		return new Way(pull(known, body, from, way.points), way.there);
	}

	/** @param fits whether there is room for it there */
	private static Way search(Air known, Body body, Vec3 from, Vec3 to, boolean fits, int most) {
		int gx = Mth.floor(to.x), gy = Mth.floor(to.y + 0.1), gz = Mth.floor(to.z);
		Long2ObjectOpenHashMap<Step> steps = new Long2ObjectOpenHashMap<>();
		PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Double.compare(a.guess, b.guess));
		Step first = new Step(Mth.floor(from.x), Mth.floor(from.y + 0.1), Mth.floor(from.z)), best = first;
		double nearest = away(first, gx, gy, gz);
		steps.put(BlockPos.asLong(first.x, first.y, first.z), first);
		open.add(first);
		boolean there = false;
		for (int looked = 0; looked < most && !open.isEmpty(); looked++) {
			Step here = open.poll();
			if (here.done) {
				looked--;
				continue;
			}
			here.done = true;
			double left = away(here, gx, gy, gz);
			if (left < nearest) {
				nearest = left;
				best = here;
			}
			if (left == 0 && fits) {
				there = true;
				best = here;
				break;
			}
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dy == 0 && dz == 0 || !passes(known, body, here, dx, dy, dz)) continue;
				int x = here.x + dx, y = here.y + dy, z = here.z + dz;
				Step next = steps.computeIfAbsent(BlockPos.asLong(x, y, z), key -> new Step(x, y, z));
				if (next.done) continue;
				double cost = here.cost + Math.sqrt(dx * dx + dy * dy + dz * dz) + bother(known, body, x, y, z);
				if (next.before != null && next.cost <= cost || next == first) continue;
				Step queued = next;
				if (next.before != null) { // it is in the queue already, which does not reorder: another one takes its place
					queued = new Step(x, y, z);
					steps.put(BlockPos.asLong(x, y, z), queued);
					next.done = true;
				}
				queued.before = here;
				queued.cost = cost;
				queued.guess = cost + EAGER * away(queued, gx, gy, gz);
				open.add(queued);
			}
		}
		List<Vec3> points = new ArrayList<>();
		for (Step step = best; step != first; step = step.before) points.add(body.in(step.x, step.y, step.z));
		Collections.reverse(points);
		if (there) {
			if (points.isEmpty()) points.add(to);
			else points.set(points.size() - 1, to);
		}
		return new Way(points, there);
	}

	private static double away(Step step, int x, int y, int z) {
		int dx = step.x - x, dy = step.y - y, dz = step.z - z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** To a block next to that one, not even brushing the corner of something. */
	private static boolean passes(Air air, Body body, Step from, int dx, int dy, int dz) {
		int tall = (int) Math.ceil(body.tall);
		for (int x = Math.min(0, dx); x <= Math.max(0, dx); x++) {
			for (int z = Math.min(0, dz); z <= Math.max(0, dz); z++) {
				for (int y = Math.min(0, dy); y < Math.max(0, dy) + tall; y++) {
					boolean own = x == 0 && z == 0 && y >= 0 && y < tall; // where it is already, whatever that is
					if (!own && !air.isFree(from.x + x, from.y + y, from.z + z)) return false;
				}
			}
		}
		return true;
	}

	/** It would rather not crawl along the ground, nor rub against the walls. */
	private static double bother(Air air, Body body, int x, int y, int z) {
		double all = air.isFree(x, y - 1, z) ? 0 : 0.6;
		int up = (int) Math.ceil(body.tall) - 1;
		if (!air.isFree(x + 1, y + up, z) || !air.isFree(x - 1, y + up, z) || !air.isFree(x, y + up, z + 1) || !air.isFree(x, y + up, z - 1)) all += 0.4;
		return all;
	}

	/** The same way without its corners, as far as that stays clear, and with a point every block or so. @param points where it starts first */
	public static List<Vec3> round(Air air, Body body, List<Vec3> points) {
		Known known = new Known(air);
		List<Vec3> round = new ArrayList<>();
		for (int i = 0; i < points.size(); i++) {
			Vec3 at = points.get(i);
			if (i == 0 || i == points.size() - 1) {
				round.add(at);
				continue;
			}
			Vec3 in = points.get(i - 1).subtract(at), out = points.get(i + 1).subtract(at);
			List<Vec3> bend = List.of(at);
			for (double wide = Math.min(8, Math.min(in.length(), out.length()) / 2); wide > 0.3; wide *= 0.7) {
				List<Vec3> wider = bend(at.add(in.normalize().scale(wide)), at, at.add(out.normalize().scale(wide)));
				if (!isClear(known, body, wider)) continue;
				bend = wider;
				break;
			}
			round.addAll(bend);
		}
		return even(round);
	}

	private static List<Vec3> bend(Vec3 a, Vec3 b, Vec3 c) {
		List<Vec3> all = new ArrayList<>();
		for (int i = 0; i <= 8; i++) all.add(a.lerp(b, i / 8.0).lerp(b.lerp(c, i / 8.0), i / 8.0));
		return all;
	}

	private static boolean isClear(Air air, Body body, List<Vec3> points) {
		for (int i = 1; i < points.size(); i++) if (!isClear(air, body, points.get(i - 1), points.get(i))) return false;
		return true;
	}

	/** The same path, with its points as far from each other all along. */
	private static List<Vec3> even(List<Vec3> points) {
		double all = 0;
		for (int i = 1; i < points.size(); i++) all += points.get(i).distanceTo(points.get(i - 1));
		if (all < 0.05) return List.of(points.getFirst());
		int n = Math.max(1, (int) Math.round(all));
		List<Vec3> even = new ArrayList<>();
		even.add(points.getFirst());
		double each = all / n, left = each;
		for (int i = 1; i < points.size() && even.size() < n; i++) {
			Vec3 from = points.get(i - 1), to = points.get(i);
			double here = to.distanceTo(from), at = left;
			for (; at <= here && even.size() < n; at += each) even.add(from.lerp(to, at / here));
			left = at - here;
		}
		even.add(points.getLast());
		return even;
	}

	/** Straight on to the furthest point that can be reached that way, and so on. */
	private static List<Vec3> pull(Air air, Body body, Vec3 from, List<Vec3> points) {
		List<Vec3> kept = new ArrayList<>();
		for (int i = 0; i < points.size(); i++) {
			int far = i;
			for (int j = i + 1; j < Math.min(points.size(), i + AHEAD); j++) if (isClear(air, body, from, points.get(j))) far = j;
			from = points.get(far);
			kept.add(from);
			i = far;
		}
		return kept;
	}
}
