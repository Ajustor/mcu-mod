package com.mcumod.phases.phase2.stone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StoneRulesTest {

	@Test
	void anotherPlayerTakesHalf() {
		assertEquals(8f, StoneRules.damage(16f, true));
		assertEquals(16f, StoneRules.damage(16f, false));
	}

	@Test
	void theLanceGoesThereStaysNowhereAndComesBack() {
		double far = 20;
		assertEquals(0, StoneRules.lance(0, far));
		int there = StoneRules.lanceReaches(far);
		assertEquals(far, StoneRules.lance(there, far));
		assertTrue(StoneRules.lance(there - 1, far) < far);
		assertTrue(StoneRules.lance(there + 1, far) < far);
		assertEquals(0, StoneRules.lance(2 * there, far));
		assertEquals(0, StoneRules.lance(2 * there + 5, far));
	}

	@Test
	void aLanceThrownAtAWallRightThereStillBursts() {
		assertEquals(1, StoneRules.lanceReaches(0.2));
		assertEquals(0.2, StoneRules.lance(1, 0.2));
	}

	@Test
	void aGiantGrowsThenShrinksAndNeverOvershoots() {
		double size = 1;
		for (int i = 0; i < 40; i++) {
			double next = StoneRules.grown(size, StoneRules.GIANT);
			assertTrue(next >= size && next <= StoneRules.GIANT);
			size = next;
		}
		assertEquals(StoneRules.GIANT, size);
		for (int i = 0; i < 40; i++) size = StoneRules.grown(size, 1);
		assertEquals(1, size);
	}

	@Test
	void exileLooksAllAroundAndAlwaysAHundredBlocksAway() {
		for (int i = 0; i < StoneRules.WAYS; i++) {
			double[] to = StoneRules.exile(i, 0.7);
			assertEquals(StoneRules.EXILE, Math.hypot(to[0], to[1]), 1e-6);
		}
		double[] first = StoneRules.exile(0, 0.7), half = StoneRules.exile(StoneRules.WAYS / 2, 0.7);
		assertEquals(-first[0], half[0], 1e-6);
		assertEquals(-first[1], half[1], 1e-6);
	}

	@Test
	void whatIsPulledSlowsDownAsItArrives() {
		assertTrue(StoneRules.pull(10) > StoneRules.pull(2));
		assertTrue(StoneRules.pull(0.5) <= 0.5);
		assertFalse(StoneRules.pull(0) > 0);
	}
}
