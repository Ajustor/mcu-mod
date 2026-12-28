package com.mcumod.phases.stark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AccelerationTest {

	private final Acceleration beam = new Acceleration();

	@Test
	void takesNoMoreThanItsRate() {
		assertEquals(StarkPower.ACCELERATOR_RATE, beam.tick(1_000_000));
		assertEquals(40, beam.tick(40));
		assertEquals(StarkPower.ACCELERATOR_RATE + 40, beam.done());
	}

	@Test
	void waitsWithoutCurrent() {
		assertEquals(0, beam.tick(0));
		assertFalse(beam.isStarted());
		beam.tick(500);
		long before = beam.done();
		for (int i = 0; i < 100; i++) assertEquals(0, beam.tick(0));
		assertEquals(before, beam.done());
		assertTrue(beam.isStarted());
	}

	@Test
	void theSameAmountHoweverSlowlyItComes() {
		for (long rate : new long[] {7, 40, 200, 100_000}) {
			beam.set(0);
			long used = 0;
			int ticks = 0;
			while (!beam.isDone()) {
				used += beam.tick(rate);
				ticks++;
			}
			assertEquals(StarkPower.ACCELERATOR_TOTAL, used, "at " + rate);
			assertEquals(Math.ceilDiv(StarkPower.ACCELERATOR_TOTAL, Math.min(rate, StarkPower.ACCELERATOR_RATE)), ticks, "at " + rate);
			assertEquals(0, beam.tick(rate));
		}
	}

	@Test
	void stagesAndPercents() {
		assertEquals(1, beam.stage());
		assertEquals(0, beam.percent());
		beam.set(StarkPower.ACCELERATOR_TOTAL / 2);
		assertEquals(3, beam.stage());
		assertEquals(50, beam.percent());
		beam.set(StarkPower.ACCELERATOR_TOTAL - 1);
		assertEquals(Acceleration.STAGES, beam.stage());
		assertEquals(99, beam.percent());
		assertFalse(beam.isDone());
		beam.set(StarkPower.ACCELERATOR_TOTAL * 3);
		assertEquals(Acceleration.STAGES, beam.stage());
		assertEquals(StarkPower.ACCELERATOR_TOTAL, beam.done());
		beam.set(-5);
		assertEquals(0, beam.done());
	}

	@Test
	void theBeamOnlyGetsFasterAndStrikesTowardsTheEnd() {
		for (float part = 0.1f; part <= 1; part += 0.1f) assertTrue(Acceleration.speed(part) > Acceleration.speed(part - 0.1f));
		assertTrue(Acceleration.speed(1) < Math.PI); // any faster and it would seem to turn backwards
		assertEquals(0, Acceleration.strike(Acceleration.STRIKES));
		assertTrue(Acceleration.strike(0.8f) > 0);
		assertEquals(1, Acceleration.strike(1));
	}
}
