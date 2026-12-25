package com.mcumod.phases.phase2.stone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GauntletStonesTest {

	@Test
	void aStoneJustSetIsTheOneInUse() {
		GauntletStones stones = GauntletStones.EMPTY.with(3);
		assertTrue(stones.has(3));
		assertEquals(3, stones.selected());
		assertFalse(stones.isComplete());
	}

	@Test
	void nextSkipsTheEmptySockets() {
		GauntletStones stones = GauntletStones.EMPTY.with(1).with(4);
		assertEquals(1, stones.next().selected());
		assertEquals(4, stones.next().next().selected());
		assertSame(GauntletStones.EMPTY, GauntletStones.EMPTY.next());
	}

	@Test
	void takingOutTheOneInUseSelectsAnother() {
		GauntletStones stones = GauntletStones.EMPTY.with(1).with(4).without(4);
		assertFalse(stones.has(4));
		assertEquals(1, stones.selected());
		assertEquals(GauntletStones.EMPTY, stones.without(1));
	}

	@Test
	void sixMakeItComplete() {
		GauntletStones stones = GauntletStones.EMPTY;
		for (int i = 0; i < GauntletStones.STONES; i++) stones = stones.with(i);
		assertTrue(stones.isComplete());
	}
}
