package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShipDepartureTest {

	private static final Vec3 FAST = new Vec3(0, 1.26, -1.63), SLOW = new Vec3(0.1, 0, 0);

	private final ShipDeparture departure = new ShipDeparture();

	@Test
	void keepsTheSpeedHoweverManyTicksGoBy() {
		departure.announce(7, FAST);
		for (int i = 1; i < ShipDeparture.LASTS; i++) assertFalse(departure.tick());
		assertEquals(FAST, departure.take(7));
	}

	@Test
	void givesItOnce() {
		departure.announce(7, FAST);
		assertEquals(FAST, departure.take(7));
		assertNull(departure.take(7));
		assertFalse(departure.isPending());
	}

	@Test
	void nothingForAnotherShip() {
		departure.announce(7, FAST);
		assertNull(departure.take(8));
		assertTrue(departure.isPending(7));
	}

	@Test
	void givenUpWhenItDoesNotLeave() {
		departure.announce(7, FAST);
		int ticks = 1;
		while (!departure.tick()) ticks++;
		assertEquals(ShipDeparture.LASTS, ticks);
		assertNull(departure.take(7));
		assertFalse(departure.tick());
	}

	@Test
	void anotherDepartureReplacesIt() {
		departure.announce(7, FAST);
		for (int i = 1; i < ShipDeparture.LASTS; i++) departure.tick();
		departure.announce(7, SLOW);
		assertFalse(departure.tick());
		assertEquals(SLOW, departure.take(7));
	}

	@Test
	void forgotten() {
		departure.announce(7, FAST);
		departure.forget();
		assertFalse(departure.isPending());
		assertNull(departure.take(7));
	}
}
