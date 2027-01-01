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

	/** From above, from any side or from below: whoever flies at the planet gets in, whoever flies past or away does not. */
	@Test
	void oneComesInFromAnySide() {
		for (double[] way : new double[][]{{0, 1, 0}, {1, 0, 0}, {0, 0, -1}, {0.6, -0.8, 0}, {0, -1, 0}}) {
			Orbit.Point near = new Orbit.Point(way[0] * 205, way[1] * 205, way[2] * 205), far = new Orbit.Point(way[0] * 215, way[1] * 215, way[2] * 215);
			ShipFlight.Motion in = new ShipFlight.Motion(-way[0], -way[1], -way[2]), out = new ShipFlight.Motion(way[0], way[1], way[2]);
			assertTrue(Orbit.enters(near, in));
			assertFalse(Orbit.enters(near, out));
			assertFalse(Orbit.enters(far, in));
		}
		assertFalse(Orbit.enters(new Orbit.Point(205, 0, 0), new ShipFlight.Motion(0, 0, 3)), "past it");
	}

	/** Straight on from wherever one is, nobody is led around: at it and in, and never inside it, even if the land over there is late. */
	@Test
	void straightOnLeadsIn() {
		for (int a = 0; a < 360; a += 15) for (int b = -20; b <= 200; b += 20) {
			double x = 330 * Math.cos(Math.toRadians(a)), y = b, z = 330 * Math.sin(Math.toRadians(a)), side = Math.atan2(z, x);
			ShipFlight.Motion v = new ShipFlight.Motion(0, 0, 0);
			int in = -1;
			for (int t = 0; t < 600; t++) {
				double far = Math.sqrt(x * x + y * y + z * z);
				v = new ShipFlight.Motion(v.x() + (-x / far * 3.2 - v.x()) * 0.05, v.y() + (-y / far * 3.2 - v.y()) * 0.05, v.z() + (-z / far * 3.2 - v.z()) * 0.05);
				v = Orbit.steer(new Orbit.Point(x, y, z), v);
				x += v.x();
				y += v.y();
				z += v.z();
				assertTrue(far > Orbit.RADIUS + 5, "inside at " + a);
				if (in < 0 && Orbit.enters(new Orbit.Point(x, y, z), v)) in = t;
			}
			assertTrue(in >= 0 && in < 200, "never in from " + a + ", " + b);
			assertEquals(side, Math.atan2(z, x), 0.01, "led around");
		}
	}

	/** Coming in, the picture is the one that was there; by the time the ground shows, one is above the pole, whose picture the ground is. */
	@Test
	void thePlanetTurnsUnderWhoeverComesDown() {
		for (Orbit.Point side : new Orbit.Point[]{new Orbit.Point(1, 0, 0), new Orbit.Point(0, 1, 0), new Orbit.Point(0, -1, 0), new Orbit.Point(0.48, -0.6, 0.64)}) {
			Orbit.Point first = Orbit.over(side, Orbit.EDGE), last = Orbit.over(side, Orbit.HIDDEN);
			assertEquals(0, apart(side, first), 1e-6);
			assertEquals(0, apart(new Orbit.Point(0, 1, 0), last), 1e-6);
			for (double y = Orbit.EDGE; y > Orbit.HIDDEN; y--) {
				Orbit.Point now = Orbit.over(side, y);
				assertEquals(1, now.length(), 1e-6);
				assertTrue(apart(now, Orbit.over(side, y - 1)) < 0.022, "jerk at " + y); // just over a degree a block, from the very bottom
				assertTrue(Orbit.over(side, y - 1).y() >= now.y() - 1e-9);
			}
		}
	}

	/** A slow server lets them go on below the edge before it changes their world: the picture starts from there, and not as if it had been turning already. */
	@Test
	void thePlanetOnlyBeginsToTurnWhereOneCameIn() {
		Orbit.Point side = new Orbit.Point(0.48, -0.6, 0.64);
		for (double in : new double[]{Orbit.EDGE, 679, 620, 560}) {
			assertEquals(0, apart(side, Orbit.over(side, in, in)), 1e-9);
			assertEquals(0, apart(side, Orbit.over(side, in + 10, in)), 1e-9);
			assertEquals(0, apart(new Orbit.Point(0, 1, 0), Orbit.over(side, Orbit.HIDDEN, in)), 1e-6);
			for (double y = in; y > Orbit.HIDDEN; y--) assertTrue(Orbit.over(side, y - 1, in).y() >= Orbit.over(side, y, in).y() - 1e-9);
		}
		assertEquals(0, apart(Orbit.over(side, 600), Orbit.over(side, 600, Orbit.EDGE)), 1e-9);
	}

	private static double apart(Orbit.Point a, Orbit.Point b) {
		return new Orbit.Point(a.x() - b.x(), a.y() - b.y(), a.z() - b.z()).length();
	}

	/** What brought one nearer brings one down; what went along goes on. */
	@Test
	void speedTowardsThePlanetBecomesSpeedDown() {
		ShipFlight.Motion down = Orbit.down(new Orbit.Point(200, 0, 0), new ShipFlight.Motion(-2, 0.5, 1));
		assertEquals(0, down.x(), 1e-9);
		assertEquals(-2, down.y(), 1e-9);
		assertEquals(1, down.z(), 1e-9);
		ShipFlight.Motion same = Orbit.down(new Orbit.Point(0, 200, 0), new ShipFlight.Motion(1, -2, 0));
		assertEquals(1, same.x(), 1e-9);
		assertEquals(-2, same.y(), 1e-9);
	}

	/** Flying level where nothing but the planet shows would lead nowhere: one goes down until the ground does. */
	@Test
	void flyingOnLeadsDownToTheGround() {
		double y = Orbit.EDGE - 5;
		ShipFlight.Motion v = new ShipFlight.Motion(2, 0, 0);
		int t = 0;
		for (; t < 400 && y > Orbit.HIDDEN; t++) {
			v = Orbit.sink(y, ShipFlight.fly(v, 0, 0, 1, 0, false, false, false));
			y += v.y();
		}
		assertTrue(t < 240, "still at " + y);
		ShipFlight.Motion level = new ShipFlight.Motion(1, 0, 0);
		assertEquals(level, Orbit.sink(Orbit.HAZE, level));
		assertEquals(level, Orbit.sink(Orbit.EDGE + 1, level));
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
				in = Orbit.enters(new Orbit.Point(x, y, 0), v);
			}
			assertTrue(in, "left hanging from " + side + ": " + x + " " + y);
		}
	}

	/** A slow server needs a while to have a world ready: nobody flies through the picture of it meanwhile. */
	@Test
	void oneWaitsBeforeAWorldWithoutAirToo() {
		Orbit.Point at = new Orbit.Point(560, 0, 0);
		ShipFlight.Motion now = new ShipFlight.Motion(-3.2, 0, 0);
		for (int t = 0; t < 2000; t++) {
			now = Orbit.wait(at, new ShipFlight.Motion(-3.2, 0, 0));
			at = new Orbit.Point(at.x() + now.x(), 0, 0);
			if (at.x() > Planet.ENTERED) assertEquals(-3.2, now.x(), 1e-9, "as fast as ever until then");
		}
		assertTrue(at.x() > 200 && at.x() < Planet.ENTERED, "" + at.x());
		assertEquals(3.2, Orbit.wait(at, new ShipFlight.Motion(3.2, 0, 0)).x(), 1e-9, "and free to leave");
	}
}
