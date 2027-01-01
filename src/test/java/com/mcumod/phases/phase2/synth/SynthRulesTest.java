package com.mcumod.phases.phase2.synth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SynthRulesTest {

	@Test
	void visionLivesOnTheSunAndOnHisStone() {
		float night = SynthRules.vision(false, false, 0), sun = SynthRules.vision(true, false, 0), stone = SynthRules.vision(false, true, 0);
		assertTrue(night > 0, "never stuck for good");
		assertTrue(sun > 5 * night && stone > 5 * night);
		assertEquals(sun + stone - night, SynthRules.vision(true, true, 0), 1e-4, "both add up");
	}

	@Test
	void whatHeLearntOnlyHelpsWhatFeedsHim() {
		assertEquals(SynthRules.vision(false, false, 0), SynthRules.vision(false, false, 3), 1e-4);
		assertTrue(SynthRules.vision(true, false, 3) > 1.5f * SynthRules.vision(true, false, 0));
	}

	@Test
	void ultronLivesOnAReactor() {
		assertTrue(SynthRules.ultron(false) > 0);
		assertTrue(SynthRules.ultron(true) > 3 * SynthRules.ultron(false));
	}

	@Test
	void metalMends() {
		assertTrue(SynthRules.mends(SynthRules.Metal.VIBRANIUM, 0) > SynthRules.mends(SynthRules.Metal.TITANIUM, 0));
		assertTrue(SynthRules.mends(SynthRules.Metal.TITANIUM, 0) > SynthRules.mends(SynthRules.Metal.IRON, 0));
		assertEquals(2 * SynthRules.mends(SynthRules.Metal.IRON, 0), SynthRules.mends(SynthRules.Metal.IRON, 2), 1e-4, "half as much again a rank");
	}

	@Test
	void theDroneOneLeapsIntoIsNeverBetterThanOneWas() {
		assertEquals(0.3f, SynthRules.leaps(1f, 0), 1e-4);
		assertEquals(0.15f, SynthRules.leaps(0.5f, 0), 1e-4, "a worn drone is a worn body");
		assertEquals(0.6f, SynthRules.leaps(1f, 2), 1e-4);
		assertTrue(SynthRules.leaps(1f, 9) <= 1f);
		assertTrue(SynthRules.leapRange(2) > SynthRules.leapRange(0));
	}

	@Test
	void theLastNameComesFirstAndOnlyOnce() {
		assertEquals(java.util.List.of("b", "a"), SynthRules.remembered(java.util.List.of("a"), "b", 4));
		assertEquals(java.util.List.of("A", "b"), SynthRules.remembered(java.util.List.of("b", "a"), "A", 4));
		assertEquals(java.util.List.of("e", "d", "c", "b"), SynthRules.remembered(java.util.List.of("d", "c", "b", "a"), "e", 4));
	}
}
