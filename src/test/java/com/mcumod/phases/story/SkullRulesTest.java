package com.mcumod.phases.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.story.entity.SkullRules;
import com.mcumod.phases.story.entity.Trooper;
import org.junit.jupiter.api.Test;

class SkullRulesTest {

	/** On Hard, monsters hurt half as much again: still not all of a bare player's twenty points. */
	@Test
	void noBlowKillsAtOnce() {
		for (float blow : new float[]{SkullRules.VOLLEY, SkullRules.LUNGE, SkullRules.BURST, SkullRules.BEAM}) assertTrue(blow * 1.5f < 20 * 0.7f);
		assertTrue(SkullRules.BEAM * 1.5f * SkullRules.BEAM_LASTS / SkullRules.BEAM_EVERY < 20);
	}

	@Test
	void everyBlowIsSeenComing() {
		for (int sign : new int[]{SkullRules.VOLLEY_SIGN, SkullRules.LUNGE_SIGN, SkullRules.BURST_SIGN, SkullRules.BEAM_SIGN}) assertTrue(sign >= 20);
	}

	@Test
	void tougherAgainstMany() {
		assertEquals(220, SkullRules.health(0));
		assertEquals(220, SkullRules.health(1));
		assertEquals(484, SkullRules.health(3), 0.001);
	}

	@Test
	void takesOnlySoMuchEverySecond() {
		SkullRules rules = new SkullRules();
		assertEquals(26, rules.absorb(1000, 1, 100));
		assertEquals(0, rules.absorb(1000, 1, 100));
		assertEquals(13, rules.absorb(1000, 1, 110), 0.01);
		assertEquals(7, rules.absorb(7, 1, 200));
		assertEquals(52, new SkullRules().absorb(1000, 2, 0));
	}

	@Test
	void neverTheSameTwiceNorOutOfReach() {
		for (double roll = 0; roll < 1; roll += 0.05) for (int before = 0; before <= Trooper.BEAM; before++) for (double away : new double[]{1, 5, 15}) {
			int first = SkullRules.choose(before, away, false, roll), second = SkullRules.choose(before, away, true, roll);
			assertNotEquals(before, first);
			assertNotEquals(before, second);
			assertNotEquals(Trooper.BEAM, first);
			if (away > 9) assertNotEquals(Trooper.LUNGE, second);
		}
	}
}
