package com.mcumod.phases.octopus;

import com.mcumod.phases.octopus.GripPlanner.Probe;
import com.mcumod.phases.octopus.GripPlanner.Spot;
import java.util.Arrays;

/**
 * What there is for the claws to stand on or hold on to around somebody they carry, and how high that lets them be. Asked by whoever moves
 * themselves, and again by the server, which believes nobody. No Minecraft types, unit-tested.
 */
public final class LiftRules {

	/** Blocks over the ground without having learnt more, and what each rank adds. */
	public static final int BASE = 4, PER_RANK = 4, RANKS = 3;
	/** Feet are never lower than that over what is right under them while they are carried. */
	public static final double LOWEST = 0.6;
	/** How far a wall or a ceiling may be, from the chest. */
	public static final double WALL = 3.5;
	/** The chest over the feet; and from where the ground is looked for. */
	private static final double CHEST = 1.1, WAIST = 1.0;
	/** As {@link GripPlanner} has them stand: wider with each block. */
	private static final double WIDE = 1.2, WIDER = 0.24;
	/** Ground a little too far for what has been learnt still counts as ground: one comes down to it. */
	private static final double SLACK = 1.5;
	/** How far ahead one looks for what one is about to walk into. */
	private static final double[] AHEAD = {0.7, 1.4};
	private static final double BODY = 0.28;

	private LiftRules() {
	}

	/** How high somebody of that rank may be carried. */
	public static int highest(int rank) {
		return BASE + PER_RANK * Math.clamp(rank, 0, RANKS);
	}

	/**
	 * What there is around.
	 *
	 * @param stands at least two claws find some ground
	 * @param top    how high the claws may stand: what lies highest of all that is within their reach
	 * @param mean   how high the ground is around, on the whole
	 * @param under  the highest of what is right under the feet and just ahead, or nothing: {@link Double#NEGATIVE_INFINITY}
	 * @param wall   a wall or a ceiling to hold on to
	 */
	public record Support(boolean stands, double top, double mean, double under, boolean wall) {

		public static final Support NOTHING = new Support(false, 0, 0, Double.NEGATIVE_INFINITY, false);

		public boolean isAny() {
			return stands || wall;
		}

		/** Up to where they carry, standing on the ground. */
		public double limit(double highest) {
			return top + highest;
		}

		/** High up on a wall, no longer on the ground: they hold on. */
		public boolean climbs(double y, double highest) {
			return wall && (!stands || y > limit(highest) + 0.3);
		}
	}

	/**
	 * @param scale   that of the body
	 * @param highest how high it may be carried, in blocks
	 * @param wx      which way it wants to go, or nothing
	 * @param walls   whether walls are of any interest: they cost a few lines more
	 */
	public static Support around(double x, double y, double z, double scale, double highest, double wx, double wz, boolean walls, Probe probe) {
		double from = y + WAIST * scale, to = y - highest - SLACK;
		double[] tops = new double[17];
		int n = 0;
		double under = Double.NEGATIVE_INFINITY, sum = 0;
		Spot below = probe.find(x, from, z, x, to, z);
		if (below != null) {
			tops[n++] = below.y();
			sum += below.y();
			under = below.y();
		}
		double high = below == null ? highest : Math.max(0, y - below.y() - 1), wide = (WIDE + WIDER * high) * scale;
		for (int ring = 1; ring <= 2; ring++) for (int i = 0; i < 8; i++) {
			double angle = i * Math.PI / 4, r = wide * ring / 2, px = x + r * Math.cos(angle), pz = z + r * Math.sin(angle);
			Spot spot = probe.find(px, from, pz, px, to, pz);
			if (spot == null) continue;
			tops[n++] = spot.y();
			sum += spot.y();
		}
		for (int i = 0; i < 4; i++) under = Math.max(under, top(x + (i % 2 == 0 ? BODY : -BODY) * scale, z + (i < 2 ? BODY : -BODY) * scale, from, to, probe));
		double way = Math.sqrt(wx * wx + wz * wz);
		if (way > 1.0E-3) for (double ahead : AHEAD) under = Math.max(under, top(x + wx / way * ahead * scale, z + wz / way * ahead * scale, from, to, probe));
		boolean stands = n >= ArmTasks.STAY;
		double best = 0;
		if (stands) {
			Arrays.sort(tops, 0, n);
			int many = Math.min(ArmChain.ARMS, n);
			for (int i = 0; i < many; i++) best += tops[n - 1 - i] / many;
		}
		return new Support(stands, best, n == 0 ? 0 : sum / n, under, walls && wall(x, y + CHEST * scale, z, WALL * scale, probe));
	}

	private static double top(double x, double z, double from, double to, Probe probe) {
		Spot spot = probe.find(x, from, z, x, to, z);
		return spot == null ? Double.NEGATIVE_INFINITY : spot.y();
	}

	private static boolean wall(double x, double y, double z, double far, Probe probe) {
		if (probe.find(x, y, z, x, y + far, z) != null) return true;
		for (int i = 0; i < 8; i++) {
			double angle = i * Math.PI / 4;
			if (probe.find(x, y, z, x + far * Math.cos(angle), y, z + far * Math.sin(angle)) != null) return true;
		}
		return false;
	}
}
