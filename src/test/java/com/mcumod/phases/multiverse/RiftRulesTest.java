package com.mcumod.phases.multiverse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RiftRulesTest {

	@Test
	void fromOursItLeadsToEitherOfTheOthers() {
		Set<Integer> seen = new HashSet<>();
		for (int roll = 0; roll < 50; roll++) seen.add(RiftRules.leads(0, roll));
		assertEquals(Set.of(1, 2), seen);
	}

	@Test
	void fromAnotherItAlwaysLeadsHome() {
		for (int here = 1; here < UniverseRules.COUNT; here++) for (int roll = 0; roll < 50; roll++) assertEquals(0, RiftRules.leads(here, roll));
	}

	@Test
	void neverTwoInARow() {
		for (int here = 0; here < UniverseRules.COUNT; here++) {
			assertFalse(RiftRules.may(true, here, RiftRules.rest(here) - 1, 0));
			assertTrue(RiftRules.may(true, here, RiftRules.rest(here), 0));
			assertTrue(RiftRules.rest(here) > RiftRules.LASTS, "the last one is gone");
		}
	}

	@Test
	void rareAtHomeAndSoonForWhoeverIsStranded() {
		assertFalse(RiftRules.may(true, 0, Long.MAX_VALUE, 1));
		assertTrue(RiftRules.rest(1) * 4 <= RiftRules.rest(0));
		assertTrue(RiftRules.rare(1) * 20 <= RiftRules.rare(0));
		assertTrue(RiftRules.rest(1) + RiftRules.rare(1) * RiftRules.MINUTE <= 20 * 60 * 10, "ten minutes or so, no more");
	}

	@Test
	void oneIsToldInTimeToComeBack() {
		assertFalse(RiftRules.warns(RiftRules.WARNING + 1));
		assertTrue(RiftRules.warns(RiftRules.WARNING));
		assertFalse(RiftRules.warns(RiftRules.WARNING - 1));
		assertTrue(RiftRules.WARNING >= 20 * 20 && RiftRules.WARNING < RiftRules.LASTS / 2);
	}

	@Test
	void noneBeforeTheFirstSnap() {
		for (int here = 0; here < UniverseRules.COUNT; here++) assertFalse(RiftRules.may(false, here, Long.MAX_VALUE, 0));
	}
}
