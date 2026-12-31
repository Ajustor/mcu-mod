package com.mcumod.phases.winter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WinterRulesTest {

	@Test
	void heGoesOnceSeenOrApproached() {
		assertFalse(WinterRules.goes(0, 30));
		assertFalse(WinterRules.goes(WinterRules.SEEN - 1, 30));
		assertTrue(WinterRules.goes(WinterRules.SEEN, 30));
		assertTrue(WinterRules.goes(0, 5));
		assertTrue(WinterRules.NEAR > WinterRules.TOO_CLOSE);
	}

	@Test
	void theMoreWhoComeTheTougherHeIs() {
		assertEquals(WinterRules.health(1), WinterRules.health(0));
		assertTrue(WinterRules.health(3) > WinterRules.health(2));
		assertTrue(WinterRules.health(4) < 4 * WinterRules.health(1), "together is easier than alone");
	}

	@Test
	void rageIsWorthMoreThanItCosts() {
		assertEquals(1, WinterRules.given(0));
		assertEquals(1, WinterRules.taken(0));
		assertEquals(1.25f, WinterRules.given(1), 1e-6);
		assertEquals(1.15f, WinterRules.taken(1), 1e-6);
		assertEquals(WinterRules.FULL, WinterRules.rises(95, 11));
	}

	@Test
	void rageOnlyFallsOnceLeftAlone() {
		assertEquals(50, WinterRules.falls(50, WinterRules.CALM - 1, false));
		float fast = WinterRules.falls(50, WinterRules.CALM, false), slow = WinterRules.falls(50, WinterRules.CALM, true);
		assertTrue(fast < slow && slow < 50);
		assertEquals(50 - fast, 2 * (50 - slow), 1e-4);
		assertEquals(0, WinterRules.falls(0.1f, 1000, false));
	}

	@Test
	void nothingComesBackTooHard() {
		assertEquals(12, WinterRules.sentBack(10), 1e-5);
		assertEquals(WinterRules.MOST_SENT_BACK, WinterRules.sentBack(500));
	}

	@Test
	void behindIsBehind() {
		assertTrue(WinterRules.isBehind(0, 1, 0, -3));
		assertFalse(WinterRules.isBehind(0, 1, 0, 3));
		assertFalse(WinterRules.isBehind(0, 1, 3, 0), "nor from the side");
		assertFalse(WinterRules.isBehind(0, 0, 0, -3), "somebody who looks straight up has no back");
	}

	@Test
	void eachRankCounts() {
		assertTrue(WinterRules.smoke(3) > WinterRules.smoke(0));
		assertTrue(WinterRules.quakeReach(3) > WinterRules.quakeReach(0));
		assertTrue(WinterRules.quake(1) > WinterRules.quake(0));
	}
}
