package com.mcumod.phases.rival;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RivalRulesTest {

	@Test
	void heFleesTwiceAndNeverAgain() {
		assertEquals(0.5f, RivalRules.flees(RivalRules.FIRST));
		assertEquals(0.25f, RivalRules.flees(RivalRules.SECOND));
		assertEquals(0, RivalRules.flees(RivalRules.DUEL));
		assertEquals(0, RivalRules.flees(RivalRules.REVENGE));
	}

	@Test
	void heGetsUsedToWhatHurtHimMostAndNoMoreThanAQuarter() {
		Map<String, Float> marks = Map.of();
		for (int i = 0; i < 4; i++) marks = RivalRules.learn(marks, Map.of("shield", 40f, "fist", 12f));
		assertEquals(0.75f, RivalRules.left(marks, "shield"), 1e-6);
		assertEquals(1, RivalRules.left(marks, "fist"));
		Map<String, Float> other = RivalRules.learn(marks, Map.of("fist", 9f));
		assertEquals(1 - RivalRules.LEARNS, RivalRules.left(other, "fist"), 1e-6);
		assertSame(marks, RivalRules.learn(marks, Map.of()), "nothing hurt him");
		assertSame(marks, RivalRules.learn(marks, Map.of("shield", 0f)));
	}

	@Test
	void heGrowsWithHisHero() {
		assertTrue(RivalRules.health(200, 35, 0, 1) > RivalRules.health(200, 5, 0, 1));
		assertTrue(RivalRules.health(200, 20, 3, 1) > RivalRules.health(200, 20, 0, 1));
		assertTrue(RivalRules.health(200, 20, 0, 3) < 3 * RivalRules.health(200, 20, 0, 1), "together is easier than alone");
		assertTrue(RivalRules.strength(35, RivalRules.REVENGES) < 1.6f);
		assertTrue(RivalRules.strength(5, 0) < 1);
	}

	@Test
	void revengesAreFewAndFarBetween() {
		Rivalry past = Rivalry.NEW;
		assertFalse(past.isDueForRevenge(Long.MAX_VALUE), "they have not even met");
		past = past.fled(Map.of("a", 1f)).fled(Map.of("a", 1f));
		assertEquals(RivalRules.DUEL, past.meeting());
		assertEquals(RivalRules.DUEL, past.fled(Map.of()).meeting());
		long now = 1000;
		past = past.beaten(Map.of(), now);
		assertEquals(0, past.revenges(), "the duel is not a revenge");
		for (int i = 0; i < RivalRules.REVENGES; i++) {
			assertFalse(past.isDueForRevenge(now + RivalRules.PEACE - 1));
			now += RivalRules.PEACE;
			assertTrue(past.isDueForRevenge(now));
			past = past.beaten(Map.of(), now);
		}
		assertFalse(past.isDueForRevenge(Long.MAX_VALUE), "one day it is over");
		assertEquals(past, Rivalry.CODEC.parse(JsonOps.INSTANCE, Rivalry.CODEC.encodeStart(JsonOps.INSTANCE, past).getOrThrow()).getOrThrow());
	}

	@Test
	void goesForTheOneHeCameForMostOfTheTime() {
		assertTrue(RivalRules.minds(0));
		assertEquals(300, java.util.stream.IntStream.range(0, 400).filter(RivalRules::minds).count());
	}
}
