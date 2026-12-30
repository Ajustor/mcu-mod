package com.mcumod.phases.loki;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.loki.LokiPathRules.Blows;
import org.junit.jupiter.api.Test;

class LokiPathRulesTest {

	@Test
	void aConquerorsIllusionsLastHalfAsLong() {
		assertEquals(200, LokiPathRules.lasts(LokiPathRules.DOUBLE_LASTS, 0, false));
		assertEquals(320, LokiPathRules.lasts(LokiPathRules.DOUBLE_LASTS, 3, false));
		assertEquals(100, LokiPathRules.lasts(LokiPathRules.DOUBLE_LASTS, 0, true));
		assertEquals(160, LokiPathRules.lasts(LokiPathRules.DOUBLE_LASTS, 3, true));
		assertEquals(72, LokiPathRules.lasts(LokiPathRules.VANISHED, 1, false));
	}

	@Test
	void twoDoublesAtMost() {
		assertEquals(1, LokiPathRules.doubles(false));
		assertEquals(2, LokiPathRules.doubles(true));
	}

	@Test
	void theBoltIsWorseForTheFooledAndHalfForAPlayer() {
		assertEquals(5.5f, LokiPathRules.bolt(5.5f, false, false, false));
		assertEquals(5.5f * 1.25f, LokiPathRules.bolt(5.5f, true, false, false), 0.001f);
		assertEquals(5.5f * 1.25f, LokiPathRules.bolt(5.5f, false, true, false), 0.001f);
		assertEquals(5.5f * 1.25f * 1.25f / 2, LokiPathRules.bolt(5.5f, true, true, true), 0.001f);
		assertEquals(2.5f, LokiPathRules.blade(LokiPathRules.BLADE, true));
	}

	@Test
	void halfAsMuchAgainInTheBack() {
		assertEquals(9f, LokiPathRules.back(6, false));
		assertEquals(7.5f, LokiPathRules.back(6, true), "a player takes half of what is added");
		assertTrue(LokiPathRules.isBehind(-1));
		assertTrue(LokiPathRules.isBehind(-0.5));
		assertFalse(LokiPathRules.isBehind(0), "from the side");
		assertFalse(LokiPathRules.isBehind(1));
	}

	@Test
	void whoeverHuntsHimOrNobodyGoesForTheDouble() {
		assertTrue(LokiPathRules.isDrawn(true, false, 10, 1000));
		assertTrue(LokiPathRules.isDrawn(false, true, 10, 1000));
		assertFalse(LokiPathRules.isDrawn(false, false, 10, 1000), "busy with somebody else");
		assertFalse(LokiPathRules.isDrawn(true, false, 21, 1000), "too far");
		assertFalse(LokiPathRules.isDrawn(true, false, 10, 39), "just struck by the real one");
		assertTrue(LokiPathRules.isDrawn(true, false, 10, 40));
	}

	@Test
	void theLightOfADoubleGrows() {
		assertEquals(3.5, LokiPathRules.burst(0));
		assertEquals(5.75, LokiPathRules.burst(3));
		assertEquals(50, LokiPathRules.blinds(0, false));
		assertEquals(95, LokiPathRules.blinds(3, false));
		assertEquals(25, LokiPathRules.blinds(0, true));
	}

	@Test
	void bladesAreForged() {
		assertEquals(5f, LokiPathRules.forged(5, 0));
		assertEquals(6.8f, LokiPathRules.forged(5, 3), 0.001f);
		assertEquals(18, LokiPathRules.blades(3));
		assertTrue(LokiPathRules.COMING < LokiPathRules.SIGN, "the sign is there before any blade is seen");
		assertEquals(20, LokiPathRules.SIGN, "a second to walk out of it");
	}

	@Test
	void threeBlowsBendAWillUnlessTheFirstIsForgotten() {
		Blows blows = Blows.NONE.more(100).more(150);
		assertFalse(blows.isEnough());
		assertTrue(blows.more(200).isEnough());
		assertFalse(blows.more(150 + LokiPathRules.REMEMBERED + 1).isEnough());
		assertEquals(1, blows.more(150 + LokiPathRules.REMEMBERED + 1).count());
		assertEquals(1, Blows.NONE.more(0).count(), "at the first tick of a world");
	}

	@Test
	void theDoubleLookedAtIsTheOneExchanged() {
		assertEquals(1, LokiPathRules.closest(new double[]{-0.2, 0.9}));
		assertEquals(0, LokiPathRules.closest(new double[]{-1}), "even behind");
		assertEquals(1, LokiPathRules.closest(new double[]{Double.NaN, -0.4}), "one that is out of reach does not count");
		assertEquals(-1, LokiPathRules.closest(new double[]{Double.NaN}));
		assertEquals(-1, LokiPathRules.closest(new double[0]));
	}

	@Test
	void aDoubleWaversFromNothingToWhole() {
		assertEquals(0f, LokiPathRules.ripple(0)[0], 0.001f);
		assertArrayEquals(new float[]{1, 1}, LokiPathRules.ripple(1), 0.001f);
		assertArrayEquals(new float[]{1, 1}, LokiPathRules.ripple(7), 0.001f);
		for (float p = 0; p <= 1; p += 0.05f) for (float size : LokiPathRules.ripple(p)) assertTrue(size >= 0 && size < 1.35f, p + ": " + size);
	}
}
