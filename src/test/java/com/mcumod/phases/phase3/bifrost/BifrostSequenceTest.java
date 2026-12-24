package com.mcumod.phases.phase3.bifrost;

import static com.mcumod.phases.phase3.bifrost.BifrostSequence.BURNT;
import static com.mcumod.phases.phase3.bifrost.BifrostSequence.COLUMN;
import static com.mcumod.phases.phase3.bifrost.BifrostSequence.CROSS;
import static com.mcumod.phases.phase3.bifrost.BifrostSequence.LIFT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BifrostSequenceTest {

	@Test
	void theColumnStandsWhileItCarriesPeople() {
		for (int age = LIFT; age <= CROSS; age++) assertEquals(1f, BifrostSequence.column(age), "at " + age);
		assertEquals(0f, BifrostSequence.column(COLUMN));
	}

	@Test
	void nobodySeesTheWorldsChange() {
		assertEquals(0f, BifrostSequence.tunnel(LIFT, -1));
		assertEquals(1f, BifrostSequence.tunnel(CROSS - 1, -1));
		assertEquals(1f, BifrostSequence.tunnel(500, -1), "for as long as the other one loads");
		assertEquals(1f, BifrostSequence.tunnel(CROSS + 5, 0));
		assertEquals(0f, BifrostSequence.tunnel(CROSS + 60, 40));
	}

	@Test
	void theRunesCoolDownAndVanish() {
		float last = 1f;
		for (int age = COLUMN; age <= BURNT; age += 10) {
			float embers = BifrostSequence.embers(age);
			assertTrue(embers <= last);
			last = embers;
		}
		assertEquals(0f, BifrostSequence.embers(BURNT));
		assertEquals(0f, BifrostSequence.soot(BURNT));
	}
}
