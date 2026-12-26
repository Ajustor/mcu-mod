package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MasteryTest {

	@Test
	void growsFromLevelTenToTwenty() {
		assertEquals(0f, Mastery.cooldown("mystic", 10));
		assertEquals(0.2f, Mastery.cooldown("mystic", 15), 1e-5f);
		assertEquals(0.4f, Mastery.cooldown("mystic", 20), 1e-5f);
		assertEquals(0.25f, Mastery.charge("thor", 15), 1e-5f);
		assertEquals(0.5f, Mastery.charge("thor", 20), 1e-5f);
	}

	@Test
	void machinesAreNoFaster() {
		assertEquals(0f, Mastery.cooldown("iron_man", 20));
		assertEquals(0f, Mastery.charge("ant_man", 20));
		assertEquals(0f, Mastery.charge(null, 20));
	}

	@Test
	void addsToWhatWasBoughtWithoutReachingZero() {
		assertEquals(0.58f, Mastery.haste(0.3f, "mystic", 20), 1e-5f);
		assertEquals(0.3f, Mastery.haste(0.3f, "iron_man", 20), 1e-5f);
		assertTrue(Mastery.haste(0.99f, "hulk", 20) <= 0.85f);
	}
}
