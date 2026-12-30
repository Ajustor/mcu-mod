package com.mcumod.phases.stark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.LineSequence;
import org.junit.jupiter.api.Test;

class MachinePowerTest {

	@Test
	void aGantrySaysWhatItLacks() {
		assertEquals(4 * StarkPower.PLATFORM_PIECE, StarkPower.platformLacks(4, 0));
		assertEquals(1, StarkPower.platformLacks(4, 4 * StarkPower.PLATFORM_PIECE - 1));
		assertEquals(0, StarkPower.platformLacks(4, 4 * StarkPower.PLATFORM_PIECE));
		assertEquals(0, StarkPower.platformLacks(2, StarkPower.PLATFORM_CAPACITY));
		assertEquals(0, StarkPower.platformLacks(0, 0));
	}

	@Test
	void aFullGantryDressesTwice() {
		assertTrue(StarkPower.PLATFORM_CAPACITY >= 2 * 4 * StarkPower.PLATFORM_PIECE);
	}

	@Test
	void aSuitIsMadeForTenTimesWhatItTakesToPutItOn() {
		assertEquals(10L * StarkPower.PLATFORM_PIECE, StarkPower.LINE_RATE * LineSequence.TICKS);
		assertFalse(StarkPower.lineRuns(false, StarkPower.LINE_RATE));
		assertTrue(StarkPower.lineRuns(true, StarkPower.LINE_RATE));
		assertFalse(StarkPower.lineRuns(true, StarkPower.LINE_RATE - 1));
		assertTrue(StarkPower.lineRuns(false, StarkPower.LINE_CAPACITY));
	}

	@Test
	void aCompressorDoesNotFlickerOnATrickle() {
		assertFalse(StarkPower.compressorRuns(false, StarkPower.COMPRESSOR_RATE));
		assertTrue(StarkPower.compressorRuns(true, StarkPower.COMPRESSOR_RATE));
		assertFalse(StarkPower.compressorRuns(true, StarkPower.COMPRESSOR_RATE - 1));
		boolean running = false;
		int changes = 0;
		long stored = 0;
		for (int i = 0; i < 400; i++) {
			stored += StarkPower.COMPRESSOR_RATE / 2;
			boolean now = StarkPower.compressorRuns(running, stored);
			if (now) stored -= StarkPower.COMPRESSOR_RATE;
			if (now != running) changes++;
			running = now;
		}
		assertTrue(changes <= 400 / 10, changes + " changes");
	}
}
