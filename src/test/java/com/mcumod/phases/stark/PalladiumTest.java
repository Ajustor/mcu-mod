package com.mcumod.phases.stark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.ArcReactor;
import org.junit.jupiter.api.Test;

class PalladiumTest {

	private final PalladiumBurn burn = new PalladiumBurn();
	private int ingots;

	private boolean take() {
		return ingots > 0 && ingots-- > 0;
	}

	@Test
	void anIngotLastsAsLongAsItSays() {
		ingots = 2;
		for (int i = 0; i < 100; i++) assertTrue(burn.tick(100, this::take));
		assertEquals(1, ingots);
		assertEquals(0, burn.left());
		for (int i = 0; i < 100; i++) assertTrue(burn.tick(100, this::take));
		assertEquals(0, ingots);
		assertFalse(burn.tick(100, this::take));
	}

	@Test
	void laterReactorsNeedNone() {
		assertTrue(burn.tick(StarkPower.of(ArcReactor.NEW_ELEMENT).ingot(), this::take));
		assertEquals(0, burn.left());
	}

	@Test
	void nothingBurnsWhenNobodyTakesTheCurrent() {
		StarkPower.Output output = StarkPower.of(ArcReactor.PALLADIUM);
		ingots = 1;
		long stored = 0;
		for (int i = 0; i < 1000; i++) stored += output.make(stored, () -> burn.tick(output.ingot(), this::take));
		assertEquals(output.capacity(), stored);
		assertEquals(output.ingot() - output.capacity() / output.rate(), burn.left());
	}

	@Test
	void anIngotGivesAsMuchHoweverSlowlyItIsTaken() {
		StarkPower.Output output = StarkPower.of(ArcReactor.PALLADIUM);
		for (long rate : new long[] {7, 40, 500}) {
			ingots = 1;
			long stored = 0, taken = 0;
			for (int i = 0; i < 100_000; i++) {
				stored += output.make(stored, () -> burn.tick(output.ingot(), this::take));
				long out = Math.min(rate, stored);
				stored -= out;
				taken += out;
			}
			assertEquals(output.rate() * output.ingot(), taken, "at " + rate);
		}
	}
}
