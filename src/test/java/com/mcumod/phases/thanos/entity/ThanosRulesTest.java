package com.mcumod.phases.thanos.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.titan.TitanPlan;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ThanosRulesTest {

	@Test
	void threeTimesAndNeverBack() {
		assertEquals(1, ThanosRules.phase(420, 420, 1));
		assertEquals(2, ThanosRules.phase(280, 420, 1));
		assertEquals(3, ThanosRules.phase(140, 420, 2));
		assertEquals(3, ThanosRules.phase(245, 420, 3), "healed by the hour, he stays as he is");
	}

	@Test
	void tougherAgainstMore() {
		assertEquals(ThanosRules.HEALTH, ThanosRules.health(0));
		assertEquals(ThanosRules.HEALTH, ThanosRules.health(1));
		assertTrue(ThanosRules.health(2) > ThanosRules.health(1) && ThanosRules.health(2) < 2 * ThanosRules.health(1));
	}

	@Test
	void nobodyIsOutOfReach() {
		for (int phase = 1; phase <= 3; phase++) for (int before : new int[]{0, ThanosRules.HURL, ThanosRules.MOON}) for (double roll = 0; roll < 1; roll += 0.05) {
			int next = ThanosRules.choose(before, 25, true, phase, roll);
			assertFalse(Set.of(ThanosRules.SWEEP, ThanosRules.WHIRL, ThanosRules.POWER).contains(next), "nothing that only reaches the ground against somebody who flies");
		}
	}

	@Test
	void neverTheSameTwiceUpClose() {
		for (int phase = 1; phase <= 3; phase++) {
			Set<Integer> seen = new HashSet<>();
			int before = 0;
			for (int i = 0; i < 400; i++) {
				int next = ThanosRules.choose(before, 3, false, phase, i * 0.618 % 1);
				assertNotEquals(before, next);
				seen.add(before = next);
			}
			assertTrue(seen.size() >= 3);
		}
	}

	@Test
	void oneAloneBreaksTheHour() {
		assertFalse(ThanosRules.isBroken(2, 10));
		assertTrue(ThanosRules.isBroken(3, 3), "three blows, even weak ones");
		assertTrue(ThanosRules.isBroken(1, 30), "or a single great one");
		assertTrue(ThanosRules.SNAP_LASTS >= 120 && ThanosRules.SNAP_BLOWS * 20 < ThanosRules.SNAP_LASTS);
		assertFalse(ThanosRules.mayBegin(2, 100000));
	}

	@Test
	void heStaysOnTheDial() {
		assertTrue(ThanosRules.STANDS < TitanPlan.DIAL);
		double[] back = ThanosRules.keep(60, -80);
		assertEquals(ThanosRules.STANDS, Math.hypot(back[0], back[1]), 1e-6);
		assertEquals(5, ThanosRules.keep(5, 5)[0]);
		// Where ships come down is out of the fight.
		assertTrue(Math.hypot(TitanPlan.LAND_X, TitanPlan.LAND_Z) - 12 > ThanosRules.ARENA);
	}

	@Test
	void everyPowerHasItsColour() {
		Set<Integer> colours = new HashSet<>();
		for (int action : new int[]{ThanosRules.POWER, ThanosRules.SPACE, ThanosRules.REALITY, ThanosRules.SOUL, ThanosRules.SNAP}) colours.add(ThanosRules.light(action));
		assertEquals(5, colours.size());
	}
}
