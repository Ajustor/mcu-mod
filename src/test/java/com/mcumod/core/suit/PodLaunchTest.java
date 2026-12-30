package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PodLaunchTest {

	@Test
	void theClampsAreWideOpenBeforeItMoves() {
		for (boolean upper : new boolean[]{true, false}) {
			assertEquals(0f, PodLaunch.clamp(upper, 0f), "held at rest");
			assertEquals(1f, PodLaunch.clamp(upper, PodLaunch.LIFT));
		}
		for (float t = 0f; t <= PodLaunch.LIFT; t += 0.25f) assertEquals(0f, PodLaunch.rise(t), "still on its ramp");
		assertTrue(PodLaunch.clamp(true, 5f) > PodLaunch.clamp(false, 5f), "the upper ones first");
	}

	@Test
	void itLeavesAndTouchesDownWithoutAJolt() {
		float before = 0f, speed = 0f;
		for (float t = PodLaunch.LIFT; t <= PodLaunch.CLEAR; t += 0.25f) {
			float now = PodLaunch.rise(t), goes = (now - before) * 4f;
			assertTrue(goes >= speed - 1e-4f, "faster and faster");
			if (t < PodLaunch.LIFT + 4) assertTrue(goes < 0.05f, "hardly moving next to its ramp: " + goes);
			before = now;
			speed = goes;
		}
		assertEquals(PodLaunch.HIGH, PodLaunch.rise(PodLaunch.CLEAR), 1e-5f);
		assertEquals(PodLaunch.SPEED, (PodLaunch.rise(PodLaunch.CLEAR) - PodLaunch.rise(PodLaunch.CLEAR - 0.05f)) / 0.05f, 0.01f);
	}

	@Test
	void theJetsPushBeforeItLeavesAndNotAtRest() {
		assertEquals(0f, PodLaunch.jets(0f));
		assertTrue(PodLaunch.clamp(true, PodLaunch.IGNITE) > 0.9f, "nothing burns while the upper clamps hold");
		for (float t = PodLaunch.LIFT; t < 200f; t++) assertEquals(1f, PodLaunch.jets(t));
		assertEquals(PodSequence.jets(0f), PodLaunch.jets(PodLaunch.CLEAR), "as it comes to its owner");
		assertEquals(0f, PodLaunch.smoke(PodLaunch.IGNITE - 0.1f));
		assertEquals(1f, PodLaunch.smoke(PodLaunch.LIFT));
		assertEquals(0f, PodLaunch.smoke(PodLaunch.CLEAR), "too high for that");
	}

	@Test
	void itComesHomeOverTheSamePath() {
		int last = 60;
		for (float ticks = -1f; ticks < last + 5f; ticks += 0.5f) assertEquals(PodLaunch.at(Math.clamp(last - ticks, 0f, last), last, false), PodLaunch.at(ticks, last, true), 1e-5f);
		assertFalse(PodLaunch.warns(PodLaunch.at(last, last, true)), "at rest once it is held");
	}

	@Test
	void theLampsSayWhatIsLeft() {
		assertEquals(0, PodRamp.lamps(-1f), "no battery");
		assertEquals(1, PodRamp.lamps(0f), "empty, but there is one");
		assertEquals(3, PodRamp.lamps(0.6f));
		assertEquals(PodRamp.LAMPS, PodRamp.lamps(1f));
		Map<String, Integer> drawn = new HashMap<>();
		PodRamp.lights(0f, true, 0.4f, false, (model, at) -> drawn.merge(model, 1, Integer::sum));
		assertEquals(Map.of("veins", 1, "veins_crown", 1, "lamp", 4), drawn, "on both sides");
		drawn.clear();
		PodRamp.lights(0f, false, 1f, false, (model, at) -> drawn.merge(model, 1, Integer::sum));
		assertTrue(drawn.isEmpty(), "without current it is dark");
	}
}
