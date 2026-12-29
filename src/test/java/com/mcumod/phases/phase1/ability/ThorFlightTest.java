package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.ResourcePool;
import com.mcumod.core.abilities.ResourceType;
import org.junit.jupiter.api.Test;

class ThorFlightTest {

	private static final int PERIOD = 10;

	private static final HoverFlight.Source HAMMER = new HoverFlight.Source(player -> true, ResourceType.STAMINA, ThorFlight.PER_TICK, ThorFlight.TO_START, true);

	/** Ticks in the air on that much, as the rules of the server count them. */
	private static int aloft(float stamina) {
		ResourcePool pool = ResourcePool.createDefault().with(ResourceType.STAMINA, stamina);
		boolean flies = HAMMER.lifts(pool.get(ResourceType.STAMINA), false);
		int ticks = 0;
		while (flies) {
			pool = pool.tick(PERIOD).add(ResourceType.STAMINA, -ThorFlight.PER_TICK * PERIOD);
			ticks += PERIOD;
			flies = HAMMER.lifts(pool.get(ResourceType.STAMINA), true);
		}
		return ticks;
	}

	@Test
	void aFullGaugeLastsAboutTwentyFiveSeconds() {
		assertEquals(25 * 20, aloft(100), 30);
	}

	@Test
	void takesOffWithTenAndGoesOnToTheLastDrop() {
		assertFalse(HAMMER.lifts(9.9f, false));
		assertTrue(HAMMER.lifts(10f, false));
		assertTrue(HAMMER.lifts(0.1f, true));
		assertFalse(HAMMER.lifts(0f, true));
		assertEquals(0, aloft(9));
		assertTrue(aloft(10) >= 40, "ten must be worth leaving the ground");
	}

	@Test
	void theOthersStillStartOnAnything() {
		HoverFlight.Source cloak = new HoverFlight.Source(player -> true, ResourceType.MYSTIC_MANA, 1.1f);
		assertTrue(cloak.lifts(0.1f, false));
		assertFalse(cloak.lifts(0f, true));
		assertFalse(cloak.pulls());
	}
}
