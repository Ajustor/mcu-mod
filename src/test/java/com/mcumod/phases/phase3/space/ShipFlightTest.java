package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.space.ShipFlight.Motion;
import org.junit.jupiter.api.Test;

class ShipFlightTest {

	private static Motion fly(Motion from, int ticks, float yaw, float pitch, float forward, float left, boolean up) {
		Motion m = from;
		for (int i = 0; i < ticks; i++) m = ShipFlight.fly(m, yaw, pitch, forward, left, up, false, false);
		return m;
	}

	private static final Motion STILL = new Motion(0, 0, 0);

	@Test
	void aBetterEngineOnlyMakesItFasterAhead() {
		ShipFlight.Motion plain = new ShipFlight.Motion(0, 0, 0), better = plain, back = plain;
		for (int t = 0; t < 400; t++) {
			plain = ShipFlight.fly(plain, 0, 0, 1, 0, false, false, true);
			better = ShipFlight.fly(better, 0, 0, 1, 0, false, false, true, ShipFlight.ENGINE);
			back = ShipFlight.fly(back, 0, 0, -1, 0, false, false, true, ShipFlight.ENGINE);
		}
		assertEquals(plain.z() * ShipFlight.ENGINE, better.z(), 1e-3);
		assertEquals(-ShipFlight.REVERSE, back.z(), 1e-3);
	}

	@Test
	void goesWhereThePilotLooks() {
		Motion south = fly(STILL, 200, 0, 0, 1, 0, false);
		assertEquals(ShipFlight.CRUISE, south.z(), 0.01);
		assertEquals(0, south.x(), 1e-9);
		Motion west = fly(STILL, 200, 90, 0, 1, 0, false);
		assertEquals(-ShipFlight.CRUISE, west.x(), 0.01);
		assertTrue(fly(STILL, 200, 0, -45, 1, 0, false).y() > 1);
		assertTrue(fly(STILL, 200, 0, 45, 1, 0, false).y() < -1);
	}

	@Test
	void leftIsLeft() {
		assertTrue(fly(STILL, 50, 0, 0, 0, 1, false).x() > 0.4); // facing south, east is on the left
	}

	@Test
	void doesNotSlideOutOfATurn() {
		Motion turned = fly(fly(STILL, 200, 90, 0, 1, 0, false), 25, 180, 0, 1, 0, false);
		assertTrue(Math.abs(turned.x()) < 0.05, turned.toString());
	}

	@Test
	void hoversWhenLeftAlone() {
		assertTrue(fly(fly(STILL, 200, 0, -20, 1, 0, false), 120, 0, -20, 0, 0, false).length() < 0.001);
	}

	@Test
	void leavesTheGroundFirst() {
		Motion m = STILL;
		for (int i = 0; i < 20; i++) m = ShipFlight.fly(m, 0, 30, 1, 0, false, true, false);
		assertTrue(m.y() > 0.1);
	}

	@Test
	void neverFasterThanItShould() {
		Motion m = fly(STILL, 400, 30, -80, 1, 1, true);
		assertTrue(m.length() < ShipFlight.CRUISE + ShipFlight.LIFT + ShipFlight.STRAFE);
	}

	@Test
	void stopsShortOfLandThatIsMissingWithoutAJolt() {
		Motion m = STILL;
		for (int i = 0; i < 400; i++) m = ShipFlight.fly(m, 30, 10, 1, 0, false, false, true);
		double fast = m.length(), clear = 90;
		assertEquals(m, ShipFlight.wary(m, ShipFlight.brakesFrom(fast) + 0.01)); // far away it changes nothing
		for (int i = 0; i < 300; i++) {
			double before = m.length();
			m = ShipFlight.wary(ShipFlight.fly(m, 30, 10, 1, 0, false, false, true), clear);
			clear -= m.length();
			assertTrue(clear > 0, "over it after " + i);
			assertTrue(before - m.length() < fast * 0.2, before + " then " + m.length());
		}
		assertTrue(m.length() < 0.01 && clear < 0.5, m + ", " + clear + " left");
		assertEquals(0, ShipFlight.wary(m, 0).length());
	}

	@Test
	void settlesGentlyAndWrecksFall() {
		Motion ship = STILL, wreck = STILL;
		for (int i = 0; i < 100; i++) {
			ship = ShipFlight.drift(ship, false, false, false);
			wreck = ShipFlight.drift(wreck, true, false, false);
		}
		assertEquals(-0.28, ship.y(), 0.01);
		assertEquals(-1.6, wreck.y(), 0.01);
	}

	@Test
	void turnsTheShortWayRound() {
		float yaw = ShipFlight.turn(170, -170);
		assertTrue(yaw > 170 && yaw < 180);
		assertEquals(6, ShipFlight.turn(0, 179), 1e-6);
	}
}
