package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HammerSpinTest {

	private static final SpinMotion HELD = new SpinMotion(0f, 0f, SpinMotion.HELD);

	@Test
	void aThrowIsWorthTheTicksSpun() {
		assertEquals(new SpunThrow(1f, 1f, 1f, 1f), SpunThrow.after(0));
		assertStrength(1.3f, 1.15f, 1.25f, 1.5f, SpunThrow.after(20));
		assertStrength(1.6f, 1.3f, 1.5f, 2f, SpunThrow.after(40));
		assertEquals(SpunThrow.after(40), SpunThrow.after(4000), "no more after two seconds");
		assertEquals(SpunThrow.after(0), SpunThrow.after(-5));
	}

	private static void assertStrength(float damage, float players, float speed, float distance, SpunThrow found) {
		assertEquals(damage, found.damage(), 1e-5f);
		assertEquals(players, found.players(), 1e-5f);
		assertEquals(speed, found.speed(), 1e-5f);
		assertEquals(distance, found.distance(), 1e-5f);
	}

	/** Flown tick by tick as the game does: the air first, then the way. */
	@Test
	void itTurnsBackAtTheDistanceItIsWorth() {
		assertEquals(SpunThrow.PLAIN_TICKS, SpunThrow.after(0).ticks(), "a plain throw has not changed");
		double plain = flown(SpunThrow.after(0));
		assertEquals(39.6, plain, 0.1);
		for (int ticks = 0; ticks <= 40; ticks += 5) {
			SpunThrow strength = SpunThrow.after(ticks);
			assertEquals(strength.distance(), flown(strength) / plain, 0.04, ticks + " ticks");
			assertEquals(flown(strength), strength.reach(), 0.001);
		}
	}

	private static double flown(SpunThrow strength) {
		double speed = SpunThrow.PLAIN_SPEED * strength.speed(), way = 0;
		for (int flight = 1; flight <= strength.ticks() + 1; flight++) way += speed *= 0.99;
		return way;
	}

	@Test
	void itGathersSpeedForTwoSeconds() {
		assertEquals(0f, HELD.speedAt(0));
		assertEquals(0.5f, HELD.speedAt(20), 1e-6f);
		assertEquals(1f, HELD.speedAt(40), 1e-6f);
		assertEquals(1f, HELD.speedAt(100_000));
		assertEquals(SpinMotion.FASTEST, HELD.angleAt(100_001) - HELD.angleAt(100_000), 1e-6);
		assertEquals(0f, HELD.speedAt(-3), "the clock of a game may be a little late");
		assertEquals(0, HELD.angleAt(-3));
	}

	/** Whoever hears late that the button is up, and in time that it is over, still sees it come to rest. */
	@Test
	void onceReleasedItNeedsNobodyToStop() {
		SpinMotion released = HELD.then(40, 0);
		assertFalse(HELD.isSlowing(100_000), "held, it only stops when told to");
		int age = 1;
		while (!released.isOver(age)) assertTrue(released.isSlowing(age++), "at " + age);
		assertFalse(released.isSlowing(age));
		assertEquals(0, released.angleAt(age) % 360, 1e-3);
	}

	/** Released at any instant: no jump in place nor in speed, and it ends hanging down, still. */
	@Test
	void itStopsWithoutAJerk() {
		for (int held = 0; held <= 60; held++) {
			SpinMotion falls = HELD.then(held, 0);
			assertEquals(0, distance(HELD.angleAt(held), falls.angleAt(0)), 0.01, held + " ticks");
			assertEquals(HELD.speedAt(held), falls.speedAt(0), 1e-6f);
			double step = 0.01;
			assertEquals(HELD.speedAt(held) * SpinMotion.FASTEST, (falls.angleAt(step) - falls.angleAt(0)) / step, 1.5, "speed on screen, " + held + " ticks");
			double fastest = 0, before = falls.angleAt(0);
			int age = 0;
			while (!falls.isOver(age)) {
				double now = falls.angleAt(++age);
				fastest = Math.max(fastest, Math.abs(now - before));
				before = now;
			}
			assertTrue(age <= 22, "stopped after " + age);
			assertTrue(fastest <= Math.max(35, HELD.speedAt(held) * SpinMotion.FASTEST * 1.1), held + " ticks: " + fastest + " degrees in one tick");
			assertEquals(0, distance(0, falls.angleAt(age)), 0.01);
			assertEquals(falls.angleAt(age), falls.angleAt(age + 50));
			assertEquals(0f, falls.speedAt(age));
		}
	}

	/** Pressed again while it slows down, it goes on from there. */
	@Test
	void itIsTakenUpAgain() {
		SpinMotion falls = HELD.then(40, 0), again = falls.then(6, SpinMotion.HELD);
		assertEquals(falls.speedAt(6), again.speedAt(0), 1e-6f);
		assertEquals(0, distance(falls.angleAt(6), again.angleAt(0)), 0.01);
		assertTrue(again.speedAt(1) > again.speedAt(0));
	}

	/** Shown for a moment: rises, then stops by itself. */
	@Test
	void aShortSpinEnds() {
		SpinMotion shown = HELD.then(0, 12);
		assertEquals(0.3f, shown.speedAt(12), 1e-6f);
		assertEquals(shown.angleAt(12), shown.angleAt(12.001), 0.1);
		assertTrue(shown.speedAt(14) < 0.3f);
		assertTrue(!shown.isOver(12) && shown.isOver(30));
	}

	private static double distance(double a, double b) {
		return Math.abs(Math.IEEEremainder(a - b, 360));
	}
}
