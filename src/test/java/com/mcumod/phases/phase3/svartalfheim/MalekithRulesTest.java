package com.mcumod.phases.phase3.svartalfheim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MalekithRulesTest {

	/** Blocks a tick, on foot without running. */
	private static final double WALK = 0.216;
	private static final double SLIDES = 0.546;

	@Test
	void heIsTougherWhenTheyAreMore() {
		assertEquals(360, MalekithRules.health(0));
		assertEquals(360, MalekithRules.health(1));
		assertEquals(360 * 2.2, MalekithRules.health(3), 1.0e-6);
	}

	@Test
	void heTakesTheAetherOnce() {
		assertFalse(MalekithRules.draws(false, 217, 360));
		assertTrue(MalekithRules.draws(false, 216, 360));
		assertFalse(MalekithRules.draws(true, 10, 360));
	}

	@Test
	void whatHeDoesReachesThemAndIsNeverTheSameTwice() {
		for (int before : new int[]{0, MalekithRules.CUTS, MalekithRules.SINGULARITY, MalekithRules.WAVES, MalekithRules.LANCES, MalekithRules.BLINK})
			for (boolean aether : new boolean[]{false, true}) for (boolean high : new boolean[]{false, true}) for (double away : new double[]{1, 6, 12, 30}) for (double roll = 0; roll < 1; roll += 0.05) {
				int next = MalekithRules.choose(before, away, high, aether, 0, roll);
				if (!(next == MalekithRules.SINGULARITY && !aether)) assertNotEquals(before, next);
				if (next == MalekithRules.CUTS) assertTrue(away < MalekithRules.DASH && !high);
				if (next == MalekithRules.WAVES || next == MalekithRules.LANCES || next == MalekithRules.BLINK) assertTrue(aether);
				if (next == MalekithRules.WAVES) assertFalse(high);
				assertNotEquals(MalekithRules.UPHEAVAL, next);
			}
	}

	@Test
	void hisGreatestBlowComesNowAndThenAndOnlyWithTheAether() {
		assertEquals(MalekithRules.UPHEAVAL, MalekithRules.choose(MalekithRules.CUTS, 5, false, true, MalekithRules.UPHEAVAL_AGAIN, 0.5));
		assertNotEquals(MalekithRules.UPHEAVAL, MalekithRules.choose(MalekithRules.CUTS, 5, false, false, 5000, 0.5));
	}

	/** Ticks until somebody who walks straight away from there is out of it, from when it opens. @param first how long they waited after the first sign */
	private static int leaves(int first) {
		double at = 0.3, speed = 0;
		for (int t = first; t < MalekithRules.SINGULARITY_SIGN + MalekithRules.SINGULARITY_LASTS; t++) {
			speed += WALK * (1 - SLIDES);
			if (t >= MalekithRules.SINGULARITY_SIGN) speed -= MalekithRules.pull(at, true);
			at += speed;
			speed *= SLIDES;
			if (at > MalekithRules.PULLS) return t - MalekithRules.SINGULARITY_SIGN;
		}
		return 999;
	}

	@Test
	void whoeverWalksAwayGetsOutOfTheSingularity() {
		// At once: it hardly catches them. Half a second later: with effort, before it closes.
		assertTrue(leaves(3) < 20, "" + leaves(3));
		assertTrue(leaves(10) < MalekithRules.SINGULARITY_LASTS, "" + leaves(10));
		// Those who stand still go to its middle.
		double at = 4, speed = 0;
		for (int t = 0; t < MalekithRules.SINGULARITY_LASTS; t++) {
			speed += MalekithRules.pull(at, true);
			at -= speed;
			speed *= SLIDES;
		}
		assertTrue(at < MalekithRules.COLLAPSES, "" + at);
		assertEquals(0, MalekithRules.pull(MalekithRules.PULLS, true));
	}

	/** A jump lasts 12 ticks and is over that height for 9 of them. */
	@Test
	void aWaveIsJumpedOver() {
		int under = 0;
		for (int t = 0; t < 40; t++) if (Math.abs(MalekithRules.wave(t) - 8) <= MalekithRules.WAVE_THICK) under++;
		assertTrue(under > 0 && under <= 3, "" + under);
		assertTrue(MalekithRules.WAVE_APART > 12, "one lands before the next");
		assertEquals(-1, MalekithRules.wave(-1));
		assertEquals(-1, MalekithRules.wave(MalekithRules.rolling(1) + 1));
	}

	@Test
	void theRingsOfHisGreatestBlowLeaveRoomBetweenThem() {
		double[][] all = MalekithRules.rings(0.4);
		for (int i = 0; i < all.length; i++) for (int j = 0; j < i; j++) assertTrue(Math.hypot(all[i][0] - all[j][0], all[i][1] - all[j][1]) > 2 * MalekithRules.LANCE_WIDE + 1.5, i + " " + j);
		// Close to him, neither the lances nor anybody's back is touched.
		for (double[] one : all) assertTrue(Math.hypot(one[0], one[1]) > MalekithRules.LANCE_WIDE + 3);
	}

	@Test
	void whatHeGetsBackNeverUndoesAPhase() {
		assertEquals(0, MalekithRules.heals(10, false, 100, 360));
		assertEquals(3.6f, MalekithRules.heals(MalekithRules.IDLE, false, 300, 360), 1.0e-3);
		assertEquals(0, MalekithRules.heals(MalekithRules.IDLE, true, 216, 360), 1.0e-3);
		assertEquals(2, MalekithRules.heals(MalekithRules.IDLE, true, 214, 360), 1.0e-3);
		assertEquals(0, MalekithRules.heals(MalekithRules.IDLE, false, 360, 360), 1.0e-3);
	}

	@Test
	void hisSoldiersAreFourForOneAndNeverACrowd() {
		assertEquals(4, MalekithRules.escort(0));
		assertEquals(4, MalekithRules.escort(1));
		assertEquals(8, MalekithRules.escort(12));
		assertEquals(2, MalekithRules.help(1));
		assertEquals(6, MalekithRules.help(12));
	}

	@Test
	void theShipDoesNotJump() {
		double[] before = MalekithRules.coming(MalekithRules.FLIES);
		assertTrue(Math.hypot(before[0], before[2]) > 256, "out of sight");
		for (int left = MalekithRules.FLIES - 1; left >= 0; left--) {
			double[] now = MalekithRules.coming(left);
			assertTrue(Math.hypot(now[0] - before[0], now[1] - before[1]) < 4);
			before = now;
		}
		assertEquals(0, Math.abs(before[0]) + Math.abs(before[1]), 1.0e-9);
		for (int since = 0; since <= MalekithRules.GOES; since++) {
			double[] now = MalekithRules.going(since);
			assertTrue(Math.hypot(now[0] - before[0], now[2] - before[2]) < 6);
			before = now;
		}
		assertTrue(Math.hypot(before[0], before[2]) > 256);
	}

	/** Neither the stones that hang in the air nor what stands around: the ship goes through nothing. */
	@Test
	void theShipTouchesNothing() {
		Set<String> hit = new HashSet<>();
		for (int t = 0; t <= MalekithRules.FLIES; t += 2) {
			free(MalekithRules.coming(t), "coming " + t, hit);
			free(MalekithRules.going(t), "going " + t, hit);
		}
		assertTrue(hit.isEmpty(), hit.toString());
	}

	private static void free(double[] way, String when, Set<String> hit) {
		double yaw = Math.toRadians(way[3]), y = SvartalfPlan.GROUND + MalekithRules.HOVERS + way[1];
		for (int along = -26; along <= 36; along += 2) for (int aside = -9; aside <= 9; aside += 3) {
			int x = (int) Math.floor(SvartalfPlan.FIELD_X + way[0] - along * Math.cos(yaw) - aside * Math.sin(yaw)), z = (int) Math.floor(SvartalfPlan.FIELD_Z + way[2] - along * Math.sin(yaw) + aside * Math.cos(yaw));
			SvartalfPlan.Column column = SvartalfPlan.column(x, z);
			for (int up = -5; up <= 9; up += 2) if (column.at((int) y + up) != SvartalfPlan.Mat.AIR) hit.add(when + ": " + column.at((int) y + up) + " at " + x + " " + ((int) y + up) + " " + z);
		}
	}
}
