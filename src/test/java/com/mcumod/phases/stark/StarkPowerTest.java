package com.mcumod.phases.stark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.ArcReactor;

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
	void theReactorOfASuitGivesItsBatteryWhatItIsWorth() {
		assertEquals(0, StarkPower.regain(null));
		assertEquals(2, StarkPower.regain(ArcReactor.PALLADIUM));
		assertEquals(5, StarkPower.regain(ArcReactor.REFINED));
		assertEquals(12, StarkPower.regain(ArcReactor.NEW_ELEMENT));
		assertEquals(25, StarkPower.regain(ArcReactor.NANOTECH));
		for (ArcReactor reactor : ArcReactor.values()) assertTrue(StarkPower.regain(reactor) > StarkPower.SUIT_GUARD, "any of them outlasts a guard");
	}

	@Test
	void wornItRegainsAtTheRateOfTheBest() {
		assertEquals(0, StarkPower.regain(null, null));
		assertEquals(StarkPower.regain(null, ArcReactor.PALLADIUM), StarkPower.regain(ArcReactor.PALLADIUM, null), "wherever it is");
		assertEquals(StarkPower.regain(null, ArcReactor.PALLADIUM), StarkPower.regain(ArcReactor.PALLADIUM, ArcReactor.PALLADIUM), "and not both");
		assertEquals(StarkPower.regain(null, ArcReactor.NANOTECH), StarkPower.regain(ArcReactor.REFINED, ArcReactor.NANOTECH));
		assertEquals(StarkPower.regain(null, ArcReactor.NANOTECH), StarkPower.regain(ArcReactor.NANOTECH, ArcReactor.REFINED));
		assertEquals(10, FULL / StarkPower.regain(null, ArcReactor.PALLADIUM) / 1200f, 0.5, "minutes to fill it");
		assertEquals(1, FULL / StarkPower.regain(null, ArcReactor.NANOTECH) / 1200f, 0.05);
	}

	@Test
	void onItsOwnItFliesForFortyMinutes() {
		assertTrue(FULL / StarkPower.SUIT_FLIGHT >= 40 * 1200);
	}

	@Test
	void aDarkSuitWaitsForATenthOfItsCharge() {
		assertFalse(StarkPower.relights(ArcReactor.PALLADIUM, FULL / 10 - 1));
		assertTrue(StarkPower.relights(ArcReactor.PALLADIUM, FULL / 10));
		assertFalse(StarkPower.relights(null, 0));
		assertTrue(StarkPower.relights(null, 1), "without a reactor, as before");
	}

	@Test
	void itDoesNotTakeOffAndLandAllTheTime() {
		assertTrue(StarkPower.isLow(ArcReactor.PALLADIUM, false, FULL / 20 - 1));
		assertFalse(StarkPower.isLow(ArcReactor.PALLADIUM, false, FULL / 20));
		assertTrue(StarkPower.isLow(ArcReactor.PALLADIUM, true, FULL / 10 - 1));
		assertFalse(StarkPower.isLow(ArcReactor.PALLADIUM, true, FULL / 10));
		assertFalse(StarkPower.isLow(null, true, FULL / 20), "without a reactor, as before");
	}

	@Test
	void whoeverStepsIntoAFullSuitHasAFullGauge() {
		assertEquals(1f, StarkPower.entering(0.05f, 1f));
		assertEquals(0.5f, StarkPower.entering(0.05f, 0.5f));
		assertEquals(0.9f, StarkPower.entering(0.9f, 0.5f), "never less than they had");
		assertEquals(0.05f, StarkPower.entering(0.05f, StarkPower.SUIT_LOW), "a low one keeps what it has");
	}

	@Test
	void theBatteryPaysForItAndKeepsEnoughToGoHome() {
		assertEquals(50_000, StarkPower.entered(FULL, 400, 12.5f));
		assertEquals((long) (FULL * 0.8), StarkPower.entered(FULL, 1000, 95));
		assertEquals(0, StarkPower.entered(FULL / 10, 1000, 12.5f));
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
