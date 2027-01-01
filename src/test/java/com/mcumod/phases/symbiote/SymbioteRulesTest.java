package com.mcumod.phases.symbiote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SymbioteRulesTest {

	@Test
	void fightingMakesItHungrier() {
		float rest = SymbioteRules.FULL, fight = SymbioteRules.FULL;
		for (int i = 0; i < 300; i++) {
			rest = SymbioteRules.hunger(rest, false);
			fight = SymbioteRules.hunger(fight, true);
		}
		assertTrue(rest > 80 && fight < SymbioteRules.HUNGRY, rest + " " + fight);
		assertEquals(0, SymbioteRules.hunger(0, true));
	}

	@Test
	void noPreyFillsItAtOnce() {
		assertTrue(SymbioteRules.prey(8) < SymbioteRules.prey(20));
		assertTrue(SymbioteRules.prey(1000) < SymbioteRules.FULL / 2);
		assertEquals(SymbioteRules.FULL, SymbioteRules.eat(90, 40));
		assertTrue(SymbioteRules.isTooMuch(SymbioteRules.FULL, 5));
		assertFalse(SymbioteRules.isTooMuch(60, 40));
	}

	@Test
	void itGivesNothingWhenItStarves() {
		assertTrue(SymbioteRules.claws(80) > SymbioteRules.claws(20));
		assertEquals(0, SymbioteRules.claws(5));
		assertEquals(1, SymbioteRules.left(true, 5));
		assertEquals(1, SymbioteRules.left(false, 80));
		assertTrue(SymbioteRules.left(true, 80) < 1);
	}

	@Test
	void fireAndSoundHurt() {
		assertEquals(1, SymbioteRules.weakness(false, false));
		assertTrue(SymbioteRules.weakness(true, false) > 1);
		assertTrue(SymbioteRules.weakness(false, true) > SymbioteRules.weakness(true, false));
	}

	@Test
	void itComesOutForAFightOnly() {
		assertFalse(SymbioteRules.covers(1000, 0, 0));
		assertTrue(SymbioteRules.covers(1000, 990, 0));
		assertFalse(SymbioteRules.covers(1000, 990, 1100));
		assertFalse(SymbioteRules.covers(1000 + SymbioteRules.STAYS, 1000, 0));
	}

	@Test
	void itDecidesOnlyWhenItStarvesAndNotOften() {
		assertFalse(SymbioteRules.decides(50, 1000));
		assertFalse(SymbioteRules.decides(5, 10));
		assertTrue(SymbioteRules.decides(5, SymbioteRules.DECIDES));
	}
}
