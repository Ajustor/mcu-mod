package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HeldLeadTest {

	private static final Vec3 PLACE = new Vec3(0, 0.55, -2.5);

	/** Somebody six blocks away, who hears late and is seen late, and drifts by himself. @return how far past the place he went, and how far from it he ends */
	private static double[] held(int there, int back, Vec3 drift) {
		HeldLead lead = new HeldLead();
		Deque<Vec3> told = new ArrayDeque<>(), seen = new ArrayDeque<>();
		Vec3 at = new Vec3(0, 0, -6);
		for (int i = 0; i < there; i++) told.add(Vec3.ZERO);
		for (int i = 0; i < back; i++) seen.add(at);
		double past = 0;
		for (int t = 0; t < 40; t++) {
			seen.add(at);
			told.add(lead.pull(seen.removeFirst(), PLACE, 0.45, 1.3));
			at = at.add(told.removeFirst()).add(drift);
			past = Math.max(past, at.z - PLACE.z);
		}
		return new double[]{past, at.distanceTo(PLACE)};
	}

	@Test
	void broughtThereWithoutGoingPast() {
		for (int late = 0; late <= 4; late++) {
			double[] one = held(late, late, Vec3.ZERO);
			assertTrue(one[0] < 0.3 && one[1] < 0.2, late + " ticks each way: " + one[0] + " past it, ends " + one[1] + " away");
		}
	}

	@Test
	void whoeverStrugglesIsStillHeld() {
		double[] one = held(3, 3, new Vec3(0.03, -0.02, 0));
		assertTrue(one[1] < 0.5, one[1] + " away");
	}
}
