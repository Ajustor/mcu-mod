package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When the hand is on the reactor, and that it is on it: worked out again the way the model turns its arm. In pixels, the front of the body is at z = -2. */
class ReactorTapsTest {

	/** Where a point of the inner side of the right arm is, so many pixels below its shoulder: the palm is 6 to 10 below. */
	private static double[] inside(float age, double below) {
		float[] arm = ReactorTaps.arm(age);
		double sx = Math.sin(arm[2]), cx = Math.cos(arm[2]), sy = Math.sin(arm[3]), cy = Math.cos(arm[3]);
		return new double[]{-5 - arm[0] + below * sy * sx + cy, 2 + below * cx, -arm[1] + below * cy * sx - sy};
	}

	@Test
	void thePalmIsOnTheReactorTwice() {
		for (int tap : new int[]{ReactorTaps.FIRST, ReactorTaps.SECOND}) {
			assertEquals(1f, ReactorTaps.hold(tap), "the whole arm is at it");
			double[] palm = inside(tap, 8);
			assertEquals(0, palm[0], 0.5, "in the middle of the chest");
			assertEquals(3.5, palm[1], 0.5, "as high as the reactor");
			assertEquals(-3, palm[2], 0.5, "against it");
			assertTrue(inside(tap, 4)[2] < -1.5, "and the arm is not in the chest");
		}
		double[] between = inside((ReactorTaps.FIRST + ReactorTaps.SECOND) / 2f, 8);
		assertTrue(between[2] < -5.5, "it leaves it in between: " + between[2]);
	}

	@Test
	void itLightsUpAtEachTap() {
		assertEquals(0f, ReactorTaps.light(ReactorTaps.FIRST - 0.01f));
		assertTrue(ReactorTaps.light(ReactorTaps.FIRST) > 0.7f);
		assertTrue(ReactorTaps.light(ReactorTaps.SECOND - 0.01f) < 0.05f, "out again in between");
		assertEquals(1f, ReactorTaps.light(ReactorTaps.SECOND));
		assertEquals(1f, ReactorTaps.touch(ReactorTaps.FIRST));
		assertEquals(1f, ReactorTaps.touch(ReactorTaps.SECOND));
		assertEquals(0f, ReactorTaps.touch((ReactorTaps.FIRST + ReactorTaps.SECOND) / 2f), 0.05f);
	}

	@Test
	void itTakesHalfASecondAtMost() {
		assertTrue(ReactorTaps.SECOND <= 10);
		assertTrue(ReactorTaps.isOver(-1f) && ReactorTaps.isOver(ReactorTaps.OVER) && !ReactorTaps.isOver(0f));
	}

	@Test
	void nothingJumps() {
		assertEquals(0f, ReactorTaps.hold(0f));
		assertEquals(0f, ReactorTaps.hold(ReactorTaps.OVER));
		assertEquals(0f, ReactorTaps.lowered(0f));
		assertEquals(0f, ReactorTaps.lowered(ReactorTaps.OVER));
		assertEquals(0f, ReactorTaps.raised(0f));
		assertEquals(0f, ReactorTaps.raised(ReactorTaps.OVER));
		assertTrue(ReactorTaps.raised(ReactorTaps.FIRST) > 0.95f && ReactorTaps.raised(ReactorTaps.SECOND) == 1f);
		for (float age = 0f; age < ReactorTaps.OVER; age += 0.1f) {
			assertTrue(Math.abs(ReactorTaps.raised(age + 0.1f) - ReactorTaps.raised(age)) < 0.12f);
			assertTrue(Math.abs(ReactorTaps.hold(age + 0.1f) - ReactorTaps.hold(age)) < 0.12f);
			assertTrue(Math.abs(ReactorTaps.touch(age + 0.1f) - ReactorTaps.touch(age)) < 0.12f);
		}
	}
}
