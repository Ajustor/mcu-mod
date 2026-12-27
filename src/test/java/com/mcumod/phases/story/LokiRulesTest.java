package com.mcumod.phases.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.story.entity.LokiRules;
import com.mcumod.phases.story.entity.Trooper;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LokiRulesTest {

	@Test
	void everyBlowIsAnnouncedAndNoneIsDeadly() {
		for (int sign : new int[]{LokiRules.THROW_SIGN, LokiRules.STRIKE_SIGN, LokiRules.SPLIT_SIGN, LokiRules.SWAY_SIGN}) assertTrue(sign >= 20);
		for (float blow : new float[]{3 * LokiRules.DAGGER, LokiRules.STRIKE, LokiRules.GRIP}) assertTrue(blow * 1.5 < 20);
		// Time to get behind a pillar from anywhere on the terrace: they are at most seven blocks away, at four blocks a second.
		assertTrue(LokiRules.SWAY_SIGN >= 40);
	}

	@Test
	void moreOfThemMoreOfHim() {
		assertEquals(240, LokiRules.health(1));
		assertEquals(240, LokiRules.health(0));
		assertEquals(384, LokiRules.health(2), 1e-6);
		assertEquals(2, LokiRules.doubles(false, 1));
		assertEquals(4, LokiRules.doubles(true, 1));
		assertEquals(5, LokiRules.doubles(true, 2));
		assertEquals(6, LokiRules.doubles(true, 9));
		assertTrue(LokiRules.rest(true) < LokiRules.rest(false));
	}

	@Test
	void hisDoublesOnlyEverDoWhatTheyCanPretendTo() {
		Random random = new Random(4);
		for (int i = 0; i < 2000; i++) {
			int next = LokiRules.choose(random.nextInt(15), random.nextDouble() * 24, random.nextBoolean(), true, random.nextDouble());
			assertTrue(next == Trooper.LUNGE || next == Trooper.THROW, "" + next);
		}
	}

	@Test
	void heComesBackToHisTrickAndShowsEverything() {
		Random random = new Random(11);
		for (boolean second : new boolean[]{false, true}) {
			Set<Integer> seen = new HashSet<>();
			int before = 0, without = 0, longest = 0;
			for (int i = 0; i < 3000; i++) {
				int next = LokiRules.choose(before, random.nextDouble() * 14, second, false, random.nextDouble());
				if (next == Trooper.SPLIT || next == Trooper.SWAY) assertNotEquals(before, next);
				without = next == Trooper.SPLIT ? 0 : without + 1;
				longest = Math.max(longest, without);
				seen.add(before = next);
			}
			assertEquals(second ? Set.of(Trooper.LUNGE, Trooper.THROW, Trooper.SPLIT, Trooper.SWAY) : Set.of(Trooper.LUNGE, Trooper.THROW, Trooper.SPLIT), seen);
			assertTrue(longest < 24, "" + longest);
		}
	}

	@Test
	void nobodyIsPutOverTheEdge() {
		Random random = new Random(7);
		for (int i = 0; i < 500; i++) {
			double x = random.nextDouble() * 40 - 20, z = random.nextDouble() * 40 - 20;
			double[][] ring = LokiRules.ring(x, z, 7, 6.5, random.nextDouble());
			assertEquals(7, ring.length);
			for (double[] at : ring) assertTrue(LokiRules.holds(at[0] * 0.999, at[1] * 0.999), at[0] + " " + at[1]);
		}
		assertTrue(LokiRules.holds(0, 0));
		assertFalse(LokiRules.holds(11, 11));
		assertFalse(LokiRules.holds(0, 12));
	}

	/** The outer daggers of a hand pass on both sides of somebody ten blocks away who stands still. */
	@Test
	void oneCanStandBetweenTwoDaggers() {
		assertTrue(10 * Math.tan(Math.toRadians(LokiRules.FAN)) > 1.5);
	}
}
