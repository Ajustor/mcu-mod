package com.mcumod.phases.multiverse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BreacherRulesTest {

	@Test
	void neverAimsAtItsOwnUniverse() {
		for (int here = 0; here < UniverseRules.COUNT; here++) {
			int aim = BreacherRules.aim(here, here);
			for (int i = 0; i < 6; i++) {
				assertTrue(aim != here && aim >= 0 && aim < UniverseRules.COUNT, here + " aims at " + aim);
				aim = BreacherRules.next(here, aim);
			}
		}
	}

	@Test
	void goesThroughAllTheOthers() {
		assertEquals(2, BreacherRules.next(0, 1));
		assertEquals(1, BreacherRules.next(0, 2));
		assertEquals(2, BreacherRules.next(1, 0));
		assertEquals(0, BreacherRules.next(1, 2));
	}

	@Test
	void opensOnAFullCharge() {
		assertFalse(BreacherRules.canOpen(BreacherRules.OPENING - 1));
		assertTrue(BreacherRules.canOpen(BreacherRules.OPENING));
		assertTrue(BreacherRules.CAPACITY - BreacherRules.OPENING >= BreacherRules.UPKEEP * 20 * 20, "twenty seconds at least without any current");
	}

	@Test
	void littleToStayOpen() {
		assertTrue(BreacherRules.UPKEEP * 20 * 60 < BreacherRules.OPENING, "a minute costs less than opening");
	}
}
