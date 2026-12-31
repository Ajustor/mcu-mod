package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OrbitTest {

	@Test
	void theTwoWorldsMeet() {
		assertEquals(Orbit.HEIGHT, Orbit.height(Orbit.EDGE), 1e-9);
		// A block up is a block up on both sides of the edge.
		assertEquals(1, Orbit.height(Orbit.EDGE) - Orbit.height(Orbit.EDGE - 1), 0.02);
		assertEquals(1, Orbit.height(Orbit.EDGE + 1) - Orbit.height(Orbit.EDGE), 1e-9);
		for (double y = Orbit.LEAVING + 5; y < 900; y += 7) assertEquals(y, Orbit.altitude(Orbit.height(y)), 1e-6);
	}

	@Test
	void itOnlyEverRises() {
		for (double y = 0; y < 900; y++) assertTrue(Orbit.height(y + 1) >= Orbit.height(y));
	}

	@Test
	void theGroundIsHiddenBeforeThePlanetMoves() {
		assertEquals(0, Orbit.hidden(320));
		assertEquals(1, Orbit.hidden(Orbit.HIDDEN));
		assertEquals(Orbit.height(0), Orbit.height(Orbit.HIDDEN), 0.05);
	}

	@Test
	void oneOnlyComesInFromAbove() {
		assertTrue(Orbit.enters(new Orbit.Point(10, 205, 0), -1));
		assertFalse(Orbit.enters(new Orbit.Point(10, 205, 0), 1));
		assertFalse(Orbit.enters(new Orbit.Point(205, 0, 0), -1));
	}

	/** Whatever way one flies at the planet, holding on, one gets in and never inside it. */
	@Test
	void everyWayLeadsIn() {
		for (int a = 0; a < 360; a += 15) for (int b = -20; b <= 20; b += 20) {
			double x = 330 * Math.cos(Math.toRadians(a)), y = b, z = 330 * Math.sin(Math.toRadians(a));
			ShipFlight.Motion v = new ShipFlight.Motion(0, 0, 0);
			boolean in = false;
			for (int t = 0; t < 1200 && !in; t++) {
				double far = Math.sqrt(x * x + y * y + z * z), ty = 190 - y, flat = Math.hypot(ty, Math.hypot(x, z));
				v = new ShipFlight.Motion(v.x() + (-x / flat * 3.2 - v.x()) * 0.05, v.y() + ((flat < 40 ? -2 : ty / flat * 3.2) - v.y()) * 0.05, v.z() + (-z / flat * 3.2 - v.z()) * 0.05);
				v = Orbit.steer(new Orbit.Point(x, y, z), v);
				x += v.x();
				y += v.y();
				z += v.z();
				assertTrue(far > Orbit.RADIUS + 5, "inside at " + a);
				in = Orbit.enters(new Orbit.Point(x, y, z), v.y());
			}
			assertTrue(in, "never in from " + a + ", " + b + ": " + x + " " + y + " " + z);
		}
	}

	/** Nothing but the key to go down held: from above the middle or from above its edge, nobody is left hanging there. */
	@Test
	void straightDownLeadsInToo() {
		for (int side = 0; side <= Orbit.RADIUS + 10; side += 5) {
			double x = -side, y = 230;
			ShipFlight.Motion v = new ShipFlight.Motion(0, 0, 0);
			boolean in = false;
			for (int t = 0; t < 700 && !in; t++) {
				v = Orbit.steer(new Orbit.Point(x, y, 0), new ShipFlight.Motion(v.x() * 0.6, (v.y() - 0.15) * 0.6, 0));
				x += v.x();
				y += v.y();
				in = Orbit.enters(new Orbit.Point(x, y, 0), v.y());
			}
			assertTrue(in, "left hanging from " + side + ": " + x + " " + y);
		}
	}
}
