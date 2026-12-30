package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PantherTacticsTest {

	@Test
	void theSuitOfAKingKeepsMoreAndThatOfAHunterLess() {
		assertEquals(1f, PantherTactics.kept(0, false), 1e-6);
		assertEquals(1.3f, PantherTactics.kept(3, false), 1e-6);
		assertEquals(0.7f, PantherTactics.kept(0, true), 1e-6);
	}

	/** Most creatures are told to players up to five chunks away: past that the prey would go out by itself, the hunt still on. */
	@Test
	void theHuntEndsBeforeThePreyGoesOutOfSight() {
		assertTrue(PantherTactics.TRAIL < 5 * 16);
	}
}
