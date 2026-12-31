package com.mcumod.phases.warmachine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WarMachineTest {

	private static int shots(int from, int to) {
		int shots = 0;
		for (int tick = from; tick < to; tick++) if (WarMachine.fires(tick)) shots++;
		return shots;
	}

	@Test
	void theMinigunFiresFasterAndFaster() {
		int half = WarMachine.SPIN_UP / 2;
		assertTrue(shots(1, 1 + half) < shots(half, 2 * half));
		assertTrue(shots(half, 2 * half) < shots(2 * half, 3 * half));
		assertEquals(half, shots(2 * half, 3 * half)); // every tick, once at full speed
	}

	@Test
	void itIsAtFullSpeedForMostOfABurst() {
		assertTrue(WarMachine.SPIN_UP * 3 < WarMachine.TOO_HOT);
	}
}
