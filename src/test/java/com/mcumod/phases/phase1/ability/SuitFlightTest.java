package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.ResourceType;
import org.junit.jupiter.api.Test;

/** What a suit needs to take off, and to stay up. */
class SuitFlightTest {

	@Test
	void whoeverIsUpGoesOnToTheLastDrop() {
		assertTrue(HoverFlight.lifts(0.1f, true, false));
		assertFalse(HoverFlight.lifts(0f, true, false));
	}

	@Test
	void nobodyLeavesTheGroundOnACrumb() {
		assertFalse(HoverFlight.lifts(0f, false, false));
		assertFalse(HoverFlight.lifts(4f, false, false), "what the best reactor gives back between two looks");
		assertFalse(HoverFlight.lifts(HoverFlight.ARC_TO_START - 0.1f, false, false));
		assertTrue(HoverFlight.lifts(HoverFlight.ARC_TO_START, false, false));
	}

	@Test
	void whoeverFallsForWantOfItNeedsAFriend() {
		assertFalse(HoverFlight.lifts(HoverFlight.ARC_TO_START, false, true));
		assertFalse(HoverFlight.lifts(HoverFlight.ARC_TO_RESTART - 1f, false, true));
		assertTrue(HoverFlight.lifts(0.3f * ResourceType.ARC_ENERGY.max(), false, true));
	}

	@Test
	void aTwentiethOfTheGauge() {
		assertEquals(0.05f, HoverFlight.ARC_TO_START / ResourceType.ARC_ENERGY.max(), 1e-6f);
	}
}
