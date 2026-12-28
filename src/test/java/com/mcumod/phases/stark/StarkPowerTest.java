package com.mcumod.phases.stark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StarkPowerTest {

	private static final long FULL = StarkPower.SUIT_CAPACITY;

	@Test
	void aCallCostsWhatTheDistanceIsWorth() {
		assertEquals(1000, StarkPower.call(0));
		assertEquals(1200, StarkPower.call(20));
		assertEquals(1210, StarkPower.call(20.1));
		assertEquals(7000, StarkPower.call(600));
	}

	@Test
	void onlyAFullOneSaysAHundred() {
		assertEquals(100, StarkPower.percent(FULL, FULL));
		assertEquals(99, StarkPower.percent(FULL - 1, FULL));
		assertEquals(63, StarkPower.percent(126_000, FULL));
		assertEquals(1, StarkPower.percent(1, FULL));
		assertEquals(0, StarkPower.percent(0, FULL));
	}

	@Test
	void whatIsNeededIsAlwaysMoreThanWhatIsLeft() {
		for (long cost = StarkPower.call(0); cost < FULL + 5_000; cost += 137) {
			for (long left : new long[]{0, cost / 2, cost - 1}) assertTrue(StarkPower.percent(left, FULL) < StarkPower.needed(cost, FULL), left + " for " + cost);
			long enough = StarkPower.needed(cost, FULL) * FULL / 100;
			assertTrue(enough >= cost, enough + " for " + cost);
		}
	}

	@Test
	void aComparatorTellsAnEmptySuitFromNone() {
		assertEquals(0, StarkPower.signal(false, 0, FULL));
		assertEquals(1, StarkPower.signal(true, 0, FULL));
		assertEquals(8, StarkPower.signal(true, FULL / 2, FULL));
		assertEquals(14, StarkPower.signal(true, FULL - 1, FULL));
		assertEquals(15, StarkPower.signal(true, FULL, FULL));
	}
}
