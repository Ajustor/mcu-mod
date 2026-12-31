package com.mcumod.assistant.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CruiseTest {

	/** Flown to the end over that land, never less than a few blocks above it. */
	private static double fly(Cruise.Land land, double pace) {
		double x = 0, y = 80, z = 0;
		int ticks = 0;
		double highest = y;
		while (Math.hypot(1500 - x, 300 - z) > 4) {
			assertTrue(++ticks < 9000, "never there: " + x + " " + y + " " + z);
			Cruise.Move move = Cruise.next(land, x, y, z, 1500, 300, pace, 316);
			assertTrue(Math.sqrt(move.dx() * move.dx() + move.dy() * move.dy() + move.dz() * move.dz()) <= pace + 1e-6);
			x += move.dx();
			y += move.dy();
			z += move.dz();
			highest = Math.max(highest, y);
			assertTrue(y > land.top(x, z) + 3, "into the ground at " + x + ", " + y + " over " + land.top(x, z));
		}
		return highest;
	}

	@Test
	void overHillsAtAnySpeed() {
		for (double pace : new double[]{0.4, 1.1, 2.5, 4.1}) assertTrue(fly((x, z) -> 64 + 30 * Math.sin(x / 40) + 20 * Math.sin(z / 25), pace) < 135);
	}

	/** A cliff, straight up. */
	@Test
	void overACliff() {
		for (double pace : new double[]{0.4, 1.1, 2.5, 4.1}) fly((x, z) -> x > 600 && x < 700 ? 240 : 62, pace);
	}

	@Test
	void waitsForTheLand() {
		Cruise.Move blind = Cruise.next((x, z) -> Cruise.UNKNOWN, 0, 80, 0, 1000, 0, 2, 316), dim = Cruise.next((x, z) -> x > 20 ? Cruise.UNKNOWN : 60, 0, 80, 0, 1000, 0, 2, 316);
		assertEquals(0, blind.dx());
		assertTrue(dim.dx() > 0.3 && dim.dx() < 1.2, "" + dim);
	}

	@Test
	void neverAboveTheRoof() {
		double y = 100;
		for (int i = 0; i < 400; i++) y += Cruise.next((x, z) -> 200, 0, y, 0, 1000, 0, 2, 180).dy();
		assertTrue(y <= 180.001);
	}
}
