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
	void itComesOutUnlessStunnedOrEmpty() {
		assertTrue(SymbioteRules.mayComeOut(50, 100, 0));
		assertFalse(SymbioteRules.mayComeOut(0, 100, 0));
		assertFalse(SymbioteRules.mayComeOut(50, 100, 101));
		assertTrue(SymbioteRules.mayComeOut(50, 101, 101));
	}

	@Test
	void itDecidesOnlyWhenItStarvesAndNotOften() {
		assertFalse(SymbioteRules.decides(50, 1000));
		assertFalse(SymbioteRules.decides(5, 10));
		assertTrue(SymbioteRules.decides(5, SymbioteRules.DECIDES));
	}

	@Test
	void theThirdBlowInARowIsTheBlade() {
		assertEquals(1, SymbioteRules.strike(0, 5, false));
		assertEquals(2, SymbioteRules.strike(1, 5, false));
		assertEquals(0, SymbioteRules.strike(2, 5, false));
		assertEquals(0, SymbioteRules.strike(1, SymbioteRules.CHAIN + 1, false));
		assertEquals(0, SymbioteRules.strike(1, 5, true));
	}

	@Test
	void starvingItOnlyDoesWhatCostsNothing() {
		assertTrue(SymbioteRules.mayUse(11, 0));
		assertFalse(SymbioteRules.mayUse(11, SymbioteRules.LASH_COST));
		assertFalse(SymbioteRules.mayUse(14, SymbioteRules.SPIKES_COST));
		assertTrue(SymbioteRules.mayUse(15, SymbioteRules.SPIKES_COST));
	}

	@Test
	void theShieldIsInFront() {
		assertTrue(SymbioteRules.isInFront(0, 1, 0, 1));
		assertTrue(SymbioteRules.isInFront(0, 2, 1, 1));
		assertFalse(SymbioteRules.isInFront(0, 1, 0, -1));
		assertFalse(SymbioteRules.isInFront(0, 1, 1, 0));
	}

	@Test
	void itDevoursWhatIsWeakAndNoneOfTheGreat() {
		assertTrue(SymbioteRules.devours(5, 20, false));
		assertFalse(SymbioteRules.devours(6, 20, false));
		assertFalse(SymbioteRules.devours(1, 20, true));
	}
}
