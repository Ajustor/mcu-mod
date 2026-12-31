package com.mcumod.core.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FastMovesTest {

	private static final float ON_FOOT = 100;

	/** As the game reckons: as much for each move, up to five; beyond that as much as for one. */
	private static double far(double pace, int heard) {
		return Math.sqrt(FastMoves.limit(pace, heard, ON_FOOT) * (heard > 5 ? 1 : heard));
	}

	@Test
	void whoeverHasNoPowerIsHeldToTheRuleOfTheGame() {
		for (int heard = 1; heard < 40; heard++) assertEquals(ON_FOOT, FastMoves.limit(0, heard, ON_FOOT));
	}

	@Test
	void aPowerTakesThemAsFarAsItGoes() {
		for (double pace : new double[]{1.7, 2.06, 3}) for (int heard = 1; heard <= FastMoves.LATEST; heard++) {
			assertTrue(far(pace, heard) >= pace * heard, pace + " blocks a tick, " + heard + " moves");
			assertTrue(far(pace, heard) <= Math.max(10 * Math.sqrt(Math.min(heard, 5)), pace * heard * 1.2) + 1e-6, pace + " blocks a tick, " + heard + " moves: no further than that");
		}
	}

	@Test
	void andNoFurtherHoweverManyMovesAreHeard() {
		assertEquals(far(1.7, FastMoves.LATEST), far(1.7, 500), 1e-6);
	}
}
