package com.mcumod.phases.skull;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.skull.SkullPathRules.Charge;
import org.junit.jupiter.api.Test;

class SkullPathRulesTest {

	@Test
	void aSteadyHandTightensTheVolleyThenAddsABolt() {
		assertEquals(3, SkullPathRules.bolts(0));
		assertEquals(3, SkullPathRules.bolts(2));
		assertEquals(4, SkullPathRules.bolts(3));
		for (int rank = 1; rank <= 3; rank++) assertTrue(SkullPathRules.spread(rank) < SkullPathRules.spread(rank - 1) && SkullPathRules.spread(rank) >= 0);
	}

	@Test
	void severalCommandersAreWorthTheBestOne() {
		assertEquals(0.1f, SkullPathRules.lead(false));
		assertEquals(0.2f, SkullPathRules.lead(true));
		assertEquals(0.2f, SkullPathRules.best(0.1f, 0.2f, 0.1f));
		assertEquals(0.1f, SkullPathRules.best(0.1f, 0.1f));
		assertEquals(0f, SkullPathRules.best());
	}

	@Test
	void aVoiceCarriesFurtherAndLonger() {
		assertEquals(12, SkullPathRules.heard(0));
		assertEquals(18, SkullPathRules.heard(3));
		assertEquals(120, SkullPathRules.order(0));
		assertEquals(180, SkullPathRules.order(3));
	}

	@Test
	void blowsChargeUpToFiveAndTheSameOneDoesNotCountTwice() {
		Charge held = Charge.NONE;
		for (int i = 1; i <= 7; i++) {
			held = held.struck(i * 10);
			assertEquals(Math.min(5, i), held.count());
			assertSame(held, held.struck(i * 10 + 2));
		}
		assertTrue(held.isFull());
		assertEquals(1.2f, SkullPathRules.charged(held.count()), 1e-6f);
		assertEquals(1f, SkullPathRules.charged(0));
		assertEquals(1, Charge.NONE.struck(0).count(), "from the first tick of a world");
	}

	@Test
	void whatIsLetOutIsLostButForWhatOneHasLearntToKeep() {
		Charge full = new Charge(5, 0);
		assertEquals(0, full.spent(0).count());
		assertEquals(3, full.spent(3).count());
		assertEquals(1, new Charge(1, 0).spent(3).count(), "never more than there was");
		assertFalse(full.spent(3).isFull());
		for (int count = 1; count <= 5; count++) assertTrue(SkullPathRules.overflow(count) > SkullPathRules.overflow(count - 1) && SkullPathRules.overflowDamage(count) > SkullPathRules.overflowDamage(count - 1));
	}

	@Test
	void playersTakeHalf() {
		assertEquals(5f, SkullPathRules.against(10, true));
		assertEquals(10f, SkullPathRules.against(10, false));
	}

	@Test
	void theRayTurnsSlowlyAndGetsThere() {
		double[] north = {0, 0, -1}, east = {1, 0, 0}, south = {0, 0, 1};
		double[] way = north;
		for (int i = 1; i <= 9; i++) {
			way = SkullPathRules.turn(way, east, 10);
			assertEquals(i * 10, Math.toDegrees(Math.acos(-way[2])), 1e-6);
			assertEquals(1, Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]), 1e-9);
		}
		assertArrayEquals(east, way, 1e-6);
		assertArrayEquals(east, SkullPathRules.turn(way, east, 10), 1e-9);
		assertEquals(10, Math.toDegrees(Math.acos(-SkullPathRules.turn(north, south, 10)[2])), 1e-6, "straight behind too");
		assertEquals(1, Math.abs(SkullPathRules.turn(new double[]{0, 1, 0}, new double[]{0, -1, 0}, 90)[0]), 1e-6, "and from top to bottom");
	}
}
