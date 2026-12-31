package com.mcumod.phases.octopus;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.world.phys.Vec3;

/**
 * How a player is brought somewhere and kept there. They move themselves, as they are told, and both that and where they are come late: pulled
 * from where they are seen, they would be sent past the place and back again. So it goes by where they have been told to be, and by where they
 * are only as far as that is off the way they were given.
 */
final class HeldLead {

	/** Ticks of that way: more than the worst delay one can play with. */
	private static final int KEPT = 12;
	/** How much of what is off is put right each tick. Any more and it would swing by itself. */
	private static final double RIGHTED = 0.12;

	private final Deque<Vec3> way = new ArrayDeque<>();

	void forget() {
		way.clear();
	}

	/**
	 * What to tell them this tick.
	 *
	 * @param seen    where they are, as far as one knows
	 * @param share   of what is left of the way, each tick
	 * @param fastest blocks a tick at most
	 */
	Vec3 pull(Vec3 seen, Vec3 place, double share, double fastest) {
		if (way.isEmpty()) way.add(seen);
		Vec3 last = way.getLast(), step = place.subtract(last).scale(share);
		if (step.length() > fastest) step = step.normalize().scale(fastest);
		Vec3 off = nearest(seen).subtract(seen);
		way.add(last.add(step));
		if (way.size() > KEPT) way.removeFirst();
		return step.add(off.scale(RIGHTED));
	}

	/** On the way they were given. */
	private Vec3 nearest(Vec3 seen) {
		Vec3 best = null, from = null;
		for (Vec3 to : way) {
			Vec3 at = to;
			if (from != null) {
				Vec3 leg = to.subtract(from);
				double length = leg.lengthSqr();
				at = length < 1.0e-9 ? to : from.add(leg.scale(Math.clamp(seen.subtract(from).dot(leg) / length, 0, 1)));
			}
			if (best == null || at.distanceToSqr(seen) < best.distanceToSqr(seen)) best = at;
			from = to;
		}
		return best;
	}
}
