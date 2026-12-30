package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.entity.GrownPebble;
import org.junit.jupiter.api.Test;

class AntTacticsTest {

	@Test
	void theMiddleOfABlowIsShort() {
		assertFalse(AntTactics.midBlow(null, 100));
		assertTrue(AntTactics.midBlow(100L, 100));
		assertTrue(AntTactics.midBlow(100L, 120));
		assertFalse(AntTactics.midBlow(100L, 121));
		assertFalse(AntTactics.midBlow(500L, 100), "in another world, whose clock is behind");
	}

	@Test
	void theWaspPaysWithHerStings() {
		assertEquals(0.85f, AntTactics.sting(true), 1e-6);
		assertEquals(1f, AntTactics.sting(false), 1e-6);
	}

	@Test
	void aPebbleThenABoulderThenNothing() {
		assertTrue(GrownPebble.grown(5) < 0.1f);
		assertEquals(1f, GrownPebble.grown(20), 1e-6);
		assertEquals(0f, GrownPebble.grown(40), 1e-6);
	}
}
