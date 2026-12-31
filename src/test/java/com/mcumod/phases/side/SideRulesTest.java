package com.mcumod.phases.side;

import static com.mcumod.phases.side.Side.FREE;
import static com.mcumod.phases.side.Side.HYDRA;
import static com.mcumod.phases.side.Side.SHIELD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SideRulesTest {

	@Test
	void anOlderSaveIsOnNobodysSide() {
		assertEquals(new Allegiance(FREE, 0, Allegiance.NEVER), Allegiance.NONE);
		assertEquals(Allegiance.NONE, Allegiance.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
		assertTrue(SideRules.shoots(HYDRA, FREE, false), "HYDRA shoots on sight, as it always did");
		assertFalse(SideRules.shoots(SHIELD, FREE, false));
		assertFalse(SideRules.areComrades(HYDRA, FREE, false));
		assertFalse(SideRules.areComrades(SHIELD, FREE, false));
	}

	@Test
	void savedAndReadBack() {
		Allegiance one = new Allegiance(HYDRA, 12, 48000);
		assertEquals(one, Allegiance.CODEC.parse(JsonOps.INSTANCE, Allegiance.CODEC.encodeStart(JsonOps.INSTANCE, one).getOrThrow()).getOrThrow());
		assertEquals(FREE, Side.of("a side of some later version"));
	}

	@Test
	void onlyOpposedSidesAreFoes() {
		for (Side one : Side.values()) for (Side other : Side.values()) {
			assertEquals(SideRules.areFoes(one, other), SideRules.areFoes(other, one), one + " and " + other);
			assertEquals(one != other && one != FREE && other != FREE, SideRules.areFoes(one, other), one + " and " + other);
		}
	}

	@Test
	void soldiersKnowTheirOwn() {
		assertTrue(SideRules.areComrades(HYDRA, HYDRA, false));
		assertTrue(SideRules.areComrades(SHIELD, SHIELD, false));
		assertFalse(SideRules.areComrades(FREE, FREE, false), "nobody's soldiers are nobody's comrades");
		assertFalse(SideRules.shoots(HYDRA, HYDRA, false));
		assertTrue(SideRules.shoots(HYDRA, SHIELD, false));
		assertTrue(SideRules.shoots(SHIELD, HYDRA, false));
		assertFalse(SideRules.shoots(SHIELD, SHIELD, false));
		for (Side player : Side.values()) assertFalse(SideRules.shoots(FREE, player, true));
	}

	@Test
	void whoeverIsHeldToAccountIsNoComrade() {
		for (Side side : new Side[]{SHIELD, HYDRA}) {
			assertFalse(SideRules.areComrades(side, side, true));
			assertTrue(SideRules.shoots(side, side, true));
			assertTrue(SideRules.shoots(side, FREE, true), "cast out since");
		}
	}

	@Test
	void nobodyIsBothFoeAndComrade() {
		for (Side trooper : Side.values()) for (Side player : Side.values()) for (boolean held : new boolean[]{true, false}) {
			assertFalse(SideRules.areComrades(trooper, player, held) && SideRules.shoots(trooper, player, held));
		}
	}

	@Test
	void onceADayButTheFirstTimeAtOnce() {
		assertTrue(SideRules.mayChange(Allegiance.NONE, 0));
		Allegiance joined = SideRules.join(HYDRA, 100);
		assertEquals(new Allegiance(HYDRA, 0, 100), joined);
		assertFalse(SideRules.mayChange(joined, 100 + SideRules.DAY - 1));
		assertTrue(SideRules.mayChange(joined, 100 + SideRules.DAY));
		// Leaving is a choice too.
		assertFalse(SideRules.mayChange(SideRules.join(FREE, 30000), 30001));
	}

	@Test
	void theTrustOfTheOldSideIsLost() {
		Allegiance trusted = SideRules.trust(SideRules.join(SHIELD, 0), 40);
		assertEquals(40, trusted.trust());
		assertEquals(0, SideRules.join(HYDRA, SideRules.DAY).trust());
	}

	@Test
	void belowZeroTheyAreCastOut() {
		Allegiance one = SideRules.trust(SideRules.join(HYDRA, 500), 2);
		assertEquals(new Allegiance(HYDRA, 0, 500), SideRules.trust(one, -2), "nothing left, but still one of them");
		Allegiance out = SideRules.trust(one, -3);
		assertEquals(new Allegiance(FREE, 0, 500), out, "and that is not the change of the day");
		assertTrue(SideRules.mayChange(out, 500 + SideRules.DAY));
		assertEquals(Allegiance.NONE, SideRules.trust(Allegiance.NONE, 5), "nobody to trust them");
		assertEquals(Allegiance.NONE, SideRules.trust(Allegiance.NONE, -5));
	}

	@Test
	void onlyTheThirdBlowIsHeldAgainstThem() {
		SideRules.Blows blows = new SideRules.Blows();
		assertFalse(blows.land(0));
		assertFalse(blows.land(100));
		assertTrue(blows.land(200));
		assertTrue(blows.land(210), "and those after it");
	}

	@Test
	void blowsAreForgottenAfterTenSeconds() {
		SideRules.Blows blows = new SideRules.Blows();
		for (int i = 0; i < 20; i++) assertFalse(blows.land(i * 101L), "never three within ten seconds");
	}

	@Test
	void whatHitsThreeAtOnceIsOneBlow() {
		SideRules.Blows blows = new SideRules.Blows();
		for (int i = 0; i < 5; i++) assertFalse(blows.land(40));
		assertFalse(blows.land(60));
		assertTrue(blows.land(80));
	}

	// ------------------------------------------------------------------------------------------------ beating somebody of the other side

	@Test
	void eachOpponentCountsOnceADay() {
		UUID one = new UUID(1, 1), other = new UUID(1, 2);
		Beaten first = Beaten.NOBODY.beat(one, 7);
		assertNotSame(Beaten.NOBODY, first);
		assertSame(first, first.beat(one, 7), "the same twice");
		Beaten second = first.beat(other, 7);
		assertEquals(Set.of(one, other), second.who(), "a second one");
		assertSame(second, second.beat(one, 7));
		assertEquals(new Beaten(8, Set.of(one)), second.beat(one, 8), "a new day");
		assertNotSame(Beaten.NOBODY, Beaten.NOBODY.beat(one, 0), "the very first day too");
	}

	@Test
	void whoWasBeatenIsSavedAndAnOlderPlayerBeatNobody() {
		Beaten some = Beaten.NOBODY.beat(new UUID(1, 1), 7).beat(new UUID(3, 2), 7);
		assertEquals(some, Beaten.CODEC.parse(JsonOps.INSTANCE, Beaten.CODEC.encodeStart(JsonOps.INSTANCE, some).getOrThrow()).getOrThrow());
		assertEquals(Beaten.NOBODY, Beaten.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
	}
}
