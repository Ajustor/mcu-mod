package com.mcumod.phases.hela.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class HelaRulesTest {

	@Test
	void theFanIsEvenAndLooksAhead() {
		double[] fan = HelaRules.fan(5, 34);
		assertEquals(0, fan[2]);
		assertEquals(-34, fan[0]);
		assertEquals(34, fan[4]);
		assertEquals(1, HelaRules.fan(1, 34).length);
		// Between two blades there is room for somebody ten blocks away, even once she throws seven.
		double[] many = HelaRules.fan(HelaRules.blades(true), HelaRules.FAN);
		assertTrue(Math.toRadians(many[1] - many[0]) * 10 > 1.6);
	}

	/** Whatever is drawn, each wall has one way through, inside the room, that one can reach in time. */
	@Test
	void everyWallHasAWayThrough() {
		for (double start = -12; start <= 12; start += 1.5) for (double roll = 0; roll < 1; roll += 0.13) for (double other = 0; other < 1; other += 0.13) {
			double[] gaps = HelaRules.gaps(start, roll, other);
			assertEquals(3, gaps.length);
			for (int i = 0; i < 3; i++) {
				double gap = gaps[i];
				assertTrue(Math.abs(gap) < HelaRules.NAVE - HelaRules.GAP, "in the room: " + gap);
				double[] wall = HelaRules.wall(gap);
				assertTrue(wall.length >= 10, "a wall");
				assertTrue(Arrays.stream(wall).noneMatch(x -> Math.abs(x - gap) <= HelaRules.GAP));
				if (i > 0) {
					double apart = Math.abs(gap - gaps[i - 1]);
					assertTrue(apart > 2.5, "not in line with the last: " + apart);
					assertTrue(apart < 8, "near enough: " + apart);
				}
			}
		}
	}

	@Test
	void sheNeverDoesTheSameTwice() {
		for (int before : new int[]{Hela.SPIKES, Hela.FAN, Hela.SLASH, Hela.WALLS, Hela.WIND_UP}) for (double away = 0.5; away < 25; away += 0.5) for (double roll = 0; roll < 1; roll += 0.05) for (boolean second : new boolean[]{false, true}) {
			int next = HelaRules.choose(before, away, second, false, roll);
			assertNotEquals(before, next);
			if (next == Hela.WALLS) assertTrue(second, "only once her antlers are out");
			if (next == Hela.SLASH) assertTrue(away < 4.5);
			assertNotEquals(Hela.WALLS, HelaRules.choose(before, away, second, true, roll), "one set of walls at a time");
		}
	}

	@Test
	void fenrisAlwaysFindsSomethingToDo() {
		for (int before : new int[]{Fenris.BITE, Fenris.POUNCE, Fenris.RUN, Fenris.HOWL, 0}) for (double away = 0.5; away < 40; away += 0.5) for (int company = 0; company < 4; company++) {
			int next = HelaRules.prowl(before, away, 0, company, 0.99);
			if (next == Fenris.BITE) assertTrue(away < 4.5);
			if (next == Fenris.HOWL) assertTrue(company < 2);
		}
	}

	@Test
	void theWolfLeapsAtWhoeverFlies() {
		for (int before : new int[]{Fenris.BITE, Fenris.POUNCE, Fenris.RUN, Fenris.HOWL, 0}) for (double over = 5; over < 48; over++) for (int company = 0; company < 4; company++) {
			assertEquals(Fenris.POUNCE, HelaRules.prowl(before, over, over, company, 0.5));
			int next = HelaRules.prowl(before, over, over, company, 0.9);
			assertTrue(next == Fenris.POUNCE || next == Fenris.HOWL && before != Fenris.HOWL && company < 2);
		}
	}

	@Test
	void everythingIsAnnounced() {
		for (int sign : new int[]{HelaRules.SPIKE_SIGN, HelaRules.FAN_SIGN, HelaRules.SWORD_SIGN, HelaRules.SLASH_SIGN, HelaRules.WALL_SIGN, HelaRules.BITE_SIGN, HelaRules.POUNCE_SIGN, HelaRules.RUN_SIGN}) assertTrue(sign >= 13);
		assertTrue(HelaRules.HOLDS < HelaRules.CATCHES_AGAIN, "one weapon in three seconds, not all of them");
		assertEquals(HelaRules.HEALTH, HelaRules.health(HelaRules.HEALTH, 1));
		assertTrue(HelaRules.health(HelaRules.HEALTH, 3) < 3 * HelaRules.HEALTH);
	}
}
