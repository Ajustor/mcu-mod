package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlightBoostTest {

	private static double pace(float flyingSpeed) {
		return HoverFlight.full(flyingSpeed) * FlightBoost.factor(1, flyingSpeed, true);
	}

	@Test
	void buildsUpWhileHeldAndFadesSooner() {
		float push = 0;
		for (int i = 0; i < FlightBoost.BUILDS; i++) {
			float before = FlightBoost.factor(push, 0.05f, true);
			push = FlightBoost.next(push, true);
			assertTrue(FlightBoost.factor(push, 0.05f, true) > before);
		}
		assertEquals(1, push, 1e-3);
		assertEquals(FlightBoost.SUIT, FlightBoost.factor(1, 0.05f, true), 1e-4);
		for (int i = 0; i <= FlightBoost.FADES; i++) push = FlightBoost.next(push, false);
		assertEquals(0, push);
		assertEquals(1, FlightBoost.factor(0, 0.05f, true));
	}

	@Test
	void theFasterTheDearer() {
		for (boolean suit : new boolean[] {true, false}) {
			assertEquals(1, FlightBoost.cost(1, suit));
			float last = 0;
			for (float push = 0; push <= 1; push += 0.1f) {
				float factor = FlightBoost.factor(push, 0.05f, suit), each = FlightBoost.cost(factor, suit);
				assertTrue(each > last);
				last = each;
			}
		}
		// Even for the ground covered, with a suit.
		assertTrue(FlightBoost.cost(FlightBoost.SUIT, true) > FlightBoost.SUIT);
	}

	@Test
	void theQuickestSuitsStayTheQuickest() {
		float[] speeds = {0.045f, 0.05f, 0.055f, 0.065f, 0.07f, 0.075f, 0.085f, 0.092f, 0.12f, 0.13f};
		for (int i = 1; i < speeds.length; i++) assertTrue(pace(speeds[i]) > pace(speeds[i - 1]), "" + speeds[i]);
		assertTrue(pace(0.13f) < 4.5);
	}

	/** The Mark 50 and the Mark 85, once their nanites are thrusters. */
	@Test
	void nothingGoesAsFastAsNanites() {
		for (float speed : new float[] {0.085f, 0.092f}) {
			double nanites = HoverFlight.full(speed) * FlightBoost.factor(1, speed, true, true);
			assertTrue(nanites > pace(0.13f) * 1.1 && nanites < 5.2, "" + nanites);
			assertTrue(FlightBoost.cost(FlightBoost.factor(1, speed, true, true), true) > FlightBoost.cost(FlightBoost.factor(1, speed, true), true));
			assertEquals(1, FlightBoost.factor(0, speed, true, true));
		}
	}
}
