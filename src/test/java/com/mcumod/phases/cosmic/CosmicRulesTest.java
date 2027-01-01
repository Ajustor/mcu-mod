package com.mcumod.phases.cosmic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CosmicRulesTest {

	@Test
	void whatStrikesFillsTheGaugeUpToAPoint() {
		assertEquals(30, CosmicRules.absorbed(5, 0), 1e-4);
		assertTrue(CosmicRules.absorbed(5, 3) > CosmicRules.absorbed(5, 0));
		assertEquals(CosmicRules.absorbed(1000, 3), CosmicRules.absorbed(2000, 3), 1e-4);
		assertTrue(CosmicRules.absorbed(1000, 3) < CosmicRules.FULL);
	}

	@Test
	void playersFeelHalfOfIt() {
		assertEquals(4, CosmicRules.against(8, true), 1e-4);
		assertEquals(8, CosmicRules.against(8, false), 1e-4);
	}

	@Test
	void theEngineHurtsWhoeverIsCloseAndKillsTheWoundedOnly() {
		assertTrue(CosmicRules.BLOWS < 20);
		assertTrue(CosmicRules.BLOWS > 10);
		assertTrue(CosmicRules.isStruck(CosmicRules.CLOSE));
		assertFalse(CosmicRules.isStruck(CosmicRules.CLOSE + 0.1));
	}

	@Test
	void aJumpIsHeldForAndLostAtOnce() {
		int held = 0;
		for (int i = 0; i < CosmicRules.JUMPS; i++) {
			assertFalse(CosmicRules.leaps(held));
			held = CosmicRules.hold(held, true);
		}
		assertTrue(CosmicRules.leaps(held));
		assertEquals(0, CosmicRules.hold(held - 1, false));
	}

	@Test
	void whatTheWaysAreWorth() {
		assertEquals(1, CosmicRules.temper(false, false, false), 1e-6);
		assertTrue(CosmicRules.temper(false, false, true) > 1.3);
		assertTrue(CosmicRules.temper(true, false, true) > CosmicRules.temper(false, false, true));
		assertTrue(CosmicRules.temper(false, true, false) < 1);
	}

	@Test
	void theStarLastsLongerForWhoeverLearntIt() {
		assertTrue(CosmicRules.lasts(true) > CosmicRules.lasts(false));
	}
}
