package com.mcumod.phases.dormammu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BookRulesTest {

	@Test
	void theShortLoopTurnsThreeTimesAndEnds() {
		int turns = 0;
		for (int tick = 0; tick < 2000; tick++) if (BookRules.turns(tick)) turns++;
		assertEquals(BookRules.TURNS, turns);
		assertFalse(BookRules.isOver(BookRules.TURN * BookRules.TURNS - 1));
		assertTrue(BookRules.isOver(BookRules.TURN * BookRules.TURNS));
	}

	/** Neither more than one can have, nor so little that going back would kill. */
	@Test
	void healthStaysWithinWhatOneCanHave() {
		assertEquals(12f, BookRules.health(12, 20));
		assertEquals(20f, BookRules.health(60, 20));
		assertEquals(1f, BookRules.health(0, 20));
	}

	@Test
	void itRestsLongerThanItLasts() {
		assertTrue(BookRules.LOOP_REST > BookRules.TURN * BookRules.TURNS);
		assertTrue(BookRules.REWIND_REST > BookRules.BACK);
	}
}
