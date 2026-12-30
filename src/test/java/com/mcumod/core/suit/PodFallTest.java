package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PodFallTest {

	private static final double GRAVITY = 0.08;

	@Test
	void theTimeLeftIsThatOfTheGame() {
		double[][] fall = {{12, 0, 18}, {20, 0, 24}, {30, 0, 30}, {60, 0, 45}, {20, 1, 15}, {60, 1, 34}, {20, 3, 7}, {60, 3, 19}};
		for (double[] one : fall) assertEquals(one[2], PodFall.ticks(one[0], one[1], GRAVITY), 1, one[0] + " blocks at " + one[1]);
	}

	@Test
	void tooLowOrTooFastItComesAsToWhoStands() {
		assertEquals(0f, PodFall.pace(19.9, 0, GRAVITY));
		assertEquals(0f, PodFall.pace(20, 3, GRAVITY), "seven ticks: the pod itself would not be there");
		assertTrue(PodFall.pace(20, 0, GRAVITY) > 0f);
		assertTrue(PodFall.pace(60, 3, GRAVITY) > 0f);
	}

	@Test
	void itGoesNoFasterThanItHasTo() {
		assertEquals(1f, PodFall.pace(150, 0, GRAVITY), 1e-4f);
		assertEquals(1f, PodFall.pace(20, 0, 0.01), 1e-4f, "slow falling leaves all the time there is");
		float before = PodFall.FASTEST;
		for (double height = PodFall.HEIGHT; height < 200; height += 1) {
			float pace = PodFall.pace(height, 0, GRAVITY);
			assertTrue(pace >= 1f && pace <= before, "at " + height + ": " + pace);
			before = pace;
			assertTrue(PodSequence.BACK / pace <= PodFall.ticks(height, 0, GRAVITY), "against their back before the ground, from " + height);
			if (pace < PodFall.FASTEST) assertTrue(PodSequence.LENGTH / pace <= PodFall.ticks(height, 0, GRAVITY), "and all of it, from " + height);
		}
	}
}
