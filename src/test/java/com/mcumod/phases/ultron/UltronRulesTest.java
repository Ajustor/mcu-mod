package com.mcumod.phases.ultron;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.ultron.UprisingRules.Stage;
import com.mcumod.phases.ultron.entity.Ultron;
import com.mcumod.phases.ultron.entity.UltronRules;
import org.junit.jupiter.api.Test;

class UltronRulesTest {

	@Test
	void wavesGrowWithEachAndWithPlayers() {
		for (int i = 2; i <= UprisingRules.LAST; i++) assertTrue(UprisingRules.wave(i, 1).size() > UprisingRules.wave(i - 1, 1).size());
		assertTrue(UprisingRules.wave(1, 3).size() > UprisingRules.wave(1, 1).size());
		assertEquals(UprisingRules.wave(1, 1), UprisingRules.wave(1, 0));
	}

	@Test
	void theStoryAsksForNoMoreThanComes() {
		int all = 0;
		for (int i = 1; i <= UprisingRules.LAST; i++) all += UprisingRules.wave(i, 1).size();
		assertTrue(all >= 12 + UprisingRules.LAST, "twelve are asked for, and one of each wave may be left: " + all);
	}

	@Test
	void neverACrowd() {
		assertTrue(UprisingRules.cap(20, 10) <= 28);
		assertTrue(UprisingRules.cap(1, 45) < UprisingRules.cap(1, 10));
		assertTrue(UprisingRules.cap(1, 45) > 0);
	}

	@Test
	void theCoreGoesDownToNothingAndMends() {
		assertEquals(0, UprisingRules.strike(1, 5));
		assertEquals(UprisingRules.CORE, UprisingRules.mend(UprisingRules.CORE - 1));
	}

	@Test
	void aStageNobodyKnowsEndsIt() {
		assertEquals(Stage.WAVES, Stage.of("waves"));
		assertEquals(Stage.SETTLING, Stage.of("something_of_later"));
	}

	@Test
	void whoeverHeldDoesNotHoldAllAgain() {
		assertEquals(1, UprisingRules.first(false));
		assertEquals(UprisingRules.LAST, UprisingRules.first(true));
	}

	@Test
	void neverTheSameTwiceNorOutOfReach() {
		for (int before : new int[]{Ultron.SWEEP, Ultron.MAGNET, Ultron.COIL, Ultron.CALL}) for (double roll = 0; roll < 1; roll += 0.05) {
			assertNotEquals(before, UltronRules.choose(before, 8, 0, roll));
			assertNotEquals(Ultron.COIL, UltronRules.choose(before, 2, 0, roll));
			assertNotEquals(Ultron.CALL, UltronRules.choose(before, 8, UltronRules.COMPANY, roll));
		}
	}

	@Test
	void shootingTheMindDownPays() {
		assertTrue(UltronRules.returnsWith(true) < 0.5 && UltronRules.returnsWith(false) > 0.5);
	}

	@Test
	void theRayCrossesFromOneSideToTheOther() {
		assertEquals(-UltronRules.ARC / 2, UltronRules.angle(0, 1));
		assertEquals(UltronRules.ARC / 2, UltronRules.angle(UltronRules.SWEEP_LASTS, 1));
		assertEquals(-UltronRules.angle(5, 1), UltronRules.angle(5, -1));
	}
}
