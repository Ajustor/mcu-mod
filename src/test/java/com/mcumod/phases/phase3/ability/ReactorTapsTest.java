package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When the hand is on the reactor, and that it is on it: worked out again the way the model turns its arm. In pixels, the front of the body is at z = -2. */
class ReactorTapsTest {

	/** Where the middle of the right arm crosses that of the chest: how far down, and how far in front. */
	private static float[] crossing(float[] arm) {
		double x = Math.sin(arm[0]) * Math.sin(arm[1]), y = Math.cos(arm[0]), z = Math.sin(arm[0]) * Math.cos(arm[1]), along = 5 / x;
		return new float[]{(float) (2 + y * along), (float) (z * along), (float) along};
	}

	/** The arm glides half of the way at each tick, see BodyAnim. */
	private static float[][] poses() {
		float[][] all = new float[ReactorTaps.SECOND + 1][];
		float[] now = ReactorTaps.arm(0).clone();
		for (int age = 0; age < all.length; age++) {
			for (int i = 0; i < 3; i++) now[i] += (ReactorTaps.arm(age)[i] - now[i]) * 0.5f;
			all[age] = now.clone();
		}
		return all;
	}

	@Test
	void theHandIsOnTheReactorTwice() {
		float[][] poses = poses();
		for (int tap : new int[]{ReactorTaps.FIRST, ReactorTaps.SECOND}) {
			float[] at = crossing(poses[tap]);
			assertEquals(3.5f, at[0], 1f, "as high as the reactor");
			assertTrue(at[1] < -4.5f && at[1] > -7.5f, "the arm is two pixels thick from there, the reactor sticks out by one: " + at[1]);
			assertTrue(at[2] < 10f, "the arm is that long: " + at[2]);
		}
		assertTrue(crossing(poses[5])[1] < crossing(poses[ReactorTaps.FIRST])[1] - 2.5f, "it leaves it in between");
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
	void nothingJumpsInFirstPerson() {
		assertEquals(0f, ReactorTaps.lowered(0f));
		assertEquals(0f, ReactorTaps.lowered(ReactorTaps.OVER));
		assertEquals(0f, ReactorTaps.raised(0f));
		assertEquals(0f, ReactorTaps.raised(ReactorTaps.OVER));
		assertTrue(ReactorTaps.raised(ReactorTaps.FIRST) > 0.95f && ReactorTaps.raised(ReactorTaps.SECOND) == 1f);
		for (float age = 0f; age < ReactorTaps.OVER; age += 0.1f) {
			assertTrue(Math.abs(ReactorTaps.raised(age + 0.1f) - ReactorTaps.raised(age)) < 0.12f);
			assertTrue(Math.abs(ReactorTaps.touch(age + 0.1f) - ReactorTaps.touch(age)) < 0.12f);
		}
	}
}
