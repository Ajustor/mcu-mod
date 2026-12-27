package com.mcumod.phases.dormammu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.dormammu.BreachRules.Cause;
import com.mcumod.phases.dormammu.BreachRules.Stage;
import org.junit.jupiter.api.Test;

class BreachRulesTest {

	@Test
	void moreGuardsForMorePlayersUpToALimit() {
		assertEquals(3, BreachRules.guards(0));
		assertEquals(3, BreachRules.guards(1));
		assertEquals(4, BreachRules.guards(2));
		assertEquals(8, BreachRules.guards(40));
	}

	/** Six of them are asked for by the mission: one player alone meets more than that. */
	@Test
	void oneBreachIsEnoughForTheMission() {
		assertTrue(BreachRules.guards(1) * BreachRules.ANCHORS >= 6);
	}

	@Test
	void anotherOnlyComesToAnAnchorLeftAlone() {
		assertFalse(BreachRules.reinforces(0, 0));
		assertFalse(BreachRules.reinforces(1, BreachRules.AGAIN));
		assertTrue(BreachRules.reinforces(0, BreachRules.AGAIN));
		assertFalse(BreachRules.reinforces(0, BreachRules.AGAIN + 1));
	}

	@Test
	void theBarGoesDownWithTheAnchors() {
		assertEquals(1f, BreachRules.bar(24, 24, 24));
		assertEquals(0f, BreachRules.bar(0, 0, 0));
		assertEquals(1 / 3f, BreachRules.bar(24, -4, 0), 1e-6);
	}

	/** The picture never jumps from one stage to the next, and nothing of it stays. */
	@Test
	void theStainFollowsWithoutAJump() {
		assertEquals(0f, BreachRules.stain(Stage.NOTICE, 0));
		assertEquals(BreachRules.stain(Stage.NOTICE, Stage.NOTICE.lasts()), BreachRules.stain(Stage.OPEN, 0), 1e-6);
		assertEquals(BreachRules.spread(Stage.NOTICE, Stage.NOTICE.lasts()), BreachRules.spread(Stage.OPEN, 0), 1e-6);
		assertEquals(0f, BreachRules.stain(Stage.CLOSING, Stage.CLOSING.lasts()), 1e-6);
		assertEquals(0f, BreachRules.spread(Stage.CLOSING, Stage.CLOSING.lasts()), 1e-6);
	}

	@Test
	void whatIsNotKnownIsHarmless() {
		assertEquals(Stage.CLOSING, Stage.of("later"));
		assertEquals(Cause.WILD, Cause.of("later"));
	}
}
