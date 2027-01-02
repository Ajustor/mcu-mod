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

	@Test
	void onePicksAStoneAndGoesBackToTheOneBefore() {
		GauntletStones stones = GauntletStones.EMPTY.with(0).with(1).with(3).select(0);
		assertEquals(0, stones.selected());
		assertEquals(3, stones.back().selected());
		assertEquals(0, stones.back().back().selected(), "and forth");
	}

	@Test
	void aStoneThatIsNotThereIsNotPicked() {
		GauntletStones stones = GauntletStones.EMPTY.with(1);
		assertSame(stones, stones.select(4));
		assertSame(stones, stones.select(-1));
		assertSame(stones, stones.select(GauntletStones.STONES));
		assertSame(stones, stones.back(), "nowhere to go back to");
	}

	@Test
	void theOneBeforeMayHaveBeenTakenOut() {
		GauntletStones stones = GauntletStones.EMPTY.with(1).with(2).with(4).without(2);
		assertEquals(1, stones.back().selected(), "then it is the next one that is there");
	}

	@Test
	void aGauntletOfAnOlderVersionIsReadAsItWas() {
		var old = com.google.gson.JsonParser.parseString("{\"set\": 18, \"selected\": 4}");
		GauntletStones stones = GauntletStones.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, old).getOrThrow();
		assertEquals(18, stones.set());
		assertEquals(4, stones.selected());
		assertEquals(1, stones.back().selected());
	}

	@Test
	void eachStoneRemembersItsUniverse() {
		GauntletStones stones = GauntletStones.EMPTY.with(0, 2).with(3, 1).with(5);
		assertEquals(2, stones.universe(0));
		assertEquals(1, stones.universe(3));
		assertEquals(0, stones.universe(5));
		assertEquals(0, stones.without(0).universe(0));
		assertEquals(1, stones.without(0).universe(3));
		assertEquals(1, stones.select(3).universe(3));
	}

	@Test
	void sixOfTheSameUniverseOnly() {
		GauntletStones here = GauntletStones.EMPTY, mixed = GauntletStones.EMPTY;
		for (int i = 0; i < GauntletStones.STONES; i++) {
			here = here.with(i, 1);
			mixed = mixed.with(i, i == 4 ? 0 : 1);
		}
		assertTrue(here.isCompleteFrom(1));
		assertFalse(here.isCompleteFrom(0));
		assertTrue(mixed.isComplete());
		assertFalse(mixed.isCompleteFrom(1));
		assertFalse(mixed.isCompleteFrom(0));
		assertTrue(new GauntletStones(GauntletStones.ALL, 0).isCompleteFrom(0), "those of before are ours");
		assertFalse(here.without(2).isCompleteFrom(1));
	}

	@Test
	void packedForABody() {
		GauntletStones stones = GauntletStones.EMPTY.with(1, 2).with(4);
		GauntletStones back = GauntletStones.of(stones.pack());
		assertEquals(stones.set(), back.set());
		assertEquals(2, back.universe(1));
		assertEquals(0, back.universe(4));
		assertEquals(GauntletStones.ALL, GauntletStones.of(GauntletStones.ALL).set(), "a body from before the universes");
		assertEquals(GauntletStones.EMPTY, GauntletStones.of(0));
	}

	@Test
	void aStoneFromNowhereIsOneOfOurs() {
		GauntletStones forged = new GauntletStones(GauntletStones.ALL, 0, 0, (1 << 2 * GauntletStones.STONES) - 1);
		for (int i = 0; i < GauntletStones.STONES; i++) assertEquals(0, forged.universe(i));
		assertEquals(0, GauntletStones.of(forged.pack()).universe(5));
	}
}
