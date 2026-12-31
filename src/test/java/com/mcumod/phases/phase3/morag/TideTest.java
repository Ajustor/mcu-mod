package com.mcumod.phases.phase3.morag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TideTest {

	@Test
	void tenMinutesHighFiveLow() {
		assertEquals(Tide.HIGH, Tide.surface(0));
		assertEquals(Tide.HIGH, Tide.surface(Tide.EBB_AT - 1));
		assertEquals(Tide.LOW, Tide.surface(Tide.LOW_AT));
		assertEquals(Tide.LOW, Tide.surface(Tide.FLOOD_AT - 1));
		assertEquals(Tide.HIGH, Tide.surface(Tide.PERIOD));
		int high = 0, low = 0;
		for (int t = 0; t < Tide.PERIOD; t++) {
			if (Tide.surface(t) == Tide.HIGH) high++;
			if (Tide.surface(t) == Tide.LOW) low++;
		}
		assertTrue(high >= 12000 && high < 12000 + 2 * Tide.PACE, high + " ticks high");
		assertTrue(low >= 6000 && low < 6000 + 2 * Tide.PACE, low + " ticks low");
	}

	/** Never two layers at once, whatever the time, and the same in every period. */
	@Test
	void aLayerAtATime() {
		int turns = 0, since = 0;
		for (long t = 1; t < Tide.PERIOD * 3L; t++) {
			int now = Tide.surface(t), before = Tide.surface(t - 1);
			assertTrue(Math.abs(now - before) <= 1, "at " + t);
			assertEquals(now, Tide.surface(t + 1000L * Tide.PERIOD));
			since++;
			if (now == before) continue;
			assertTrue(since >= Tide.PACE || Tide.surface(t - 1) == Tide.HIGH || Tide.surface(t - 1) == Tide.LOW, "too fast at " + t);
			since = 0;
			turns++;
		}
		assertEquals(3 * 2 * Tide.LAYERS, turns);
	}

	@Test
	void theTurnIsKnownBeforehand() {
		for (long t = 0; t < Tide.PERIOD; t += 7) {
			long turn = t + Tide.untilTurn(t);
			Tide.Phase next = Tide.phase(turn), now = Tide.phase(t);
			assertEquals(now == Tide.Phase.HIGH || now == Tide.Phase.FLOOD ? Tide.Phase.EBB : Tide.Phase.FLOOD, next, "from " + t);
			assertEquals(0, turn % Tide.PERIOD - (next == Tide.Phase.EBB ? Tide.EBB_AT : Tide.FLOOD_AT));
		}
	}
}
