package com.mcumod.phases.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.side.Side;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What the errands go by, without a game. */
class ErrandRulesTest {

	private static final UUID ONE = new UUID(1, 2), OTHER = new UUID(3, 4);

	/** Ticks until one begins, or -1 if none does in that time. */
	private static int next(Waves waves, boolean left, int most) {
		for (int i = 1; i <= most; i++) if (waves.tick(left)) return i;
		return -1;
	}

	// ------------------------------------------------------------------------------------------------ waves

	@Test
	void aWaveComesOnceTheOneBeforeHasFallen() {
		Waves waves = new Waves();
		assertEquals(0, waves.wave());
		assertEquals(Waves.FIRST, next(waves, false, 10_000));
		assertTrue(waves.isOn());
		assertEquals(-1, next(waves, true, 600), "they are still there");
		assertFalse(waves.tick(false));
		assertFalse(waves.isOn());
		assertEquals(Waves.REST, next(waves, false, 10_000));
		assertEquals(2, waves.wave());
	}

	@Test
	void whoeverGetsNoNearerIsStuck() {
		Approach way = new Approach();
		long now = 5000;
		for (double away = 60; away > 20; away -= 0.2) assertFalse(way.isStuck(away, false, now++), "on their way");
		int still = 0;
		while (!way.isStuck(20.1, false, now++)) still++;
		assertTrue(still >= Approach.PATIENCE - 20 && still <= Approach.PATIENCE, "at the end of it, after " + still);
		for (int i = 0; i < Approach.PATIENCE; i++) assertFalse(way.isStuck(50, false, now++), "given as long again, from farther away");
		assertTrue(way.isStuck(50, false, now));
		for (int i = 0; i < 1000; i++) assertFalse(way.isStuck(12, true, now++), "they fight from there");
		assertFalse(way.isStuck(12, false, now), "the count starts from the end of the fight");
	}

	@Test
	void aWaveThatDragsOnDoesNotHoldUpTheNext() {
		Waves waves = new Waves(1, 0, true);
		assertEquals(Waves.LONGEST, next(waves, true, 10_000));
		assertEquals(2, waves.wave());
		assertTrue(waves.isOn());
	}

	@Test
	void itIsOverAfterTheThird() {
		Waves waves = new Waves();
		for (int i = 1; i <= Waves.COUNT; i++) {
			assertFalse(waves.isOver());
			assertTrue(next(waves, false, 10_000) > 0);
			assertEquals(i, waves.wave());
			waves.tick(false);
		}
		assertTrue(waves.isOver());
		assertEquals(-1, next(waves, false, 10_000), "there is no fourth");
	}

	/** Nobody has to look for the last one behind a hill for ever. */
	@Test
	void theLastDoesNotLastForEver() {
		Waves waves = new Waves(Waves.COUNT, 0, true);
		for (int i = 1; i < Waves.LAST; i++) assertFalse(waves.tick(true));
		assertFalse(waves.isOver());
		waves.tick(true);
		assertTrue(waves.isOver());
	}

	@Test
	void theyGoOnWhereTheyWereAfterAReload() {
		Waves waves = new Waves();
		next(waves, false, 10_000);
		waves.tick(false);
		for (int i = 0; i < 100; i++) waves.tick(false);
		Waves again = new Waves(waves.wave(), waves.clock(), waves.isOn());
		assertEquals(Waves.REST - 100, next(again, false, 10_000));
		assertEquals(2, again.wave());
	}

	@Test
	void eachComesFromElsewhere() {
		for (int wave = 2; wave <= Waves.COUNT; wave++) {
			double turn = Waves.angle(1, wave) - Waves.angle(1, wave - 1);
			assertTrue(Math.cos(turn) < 0.01, "not from the same side as the one before");
		}
	}

	// ------------------------------------------------------------------------------------------------ staying with something

	@Test
	void itTakesAsLongAsItTakesAndOnlyIfOneStays() {
		Hold hold = new Hold(160);
		assertFalse(hold.tick(true), "nobody has begun");
		assertFalse(hold.isOn());
		hold.begin();
		int ticks = 0;
		while (!hold.isDone()) {
			hold.tick(true);
			ticks++;
		}
		assertEquals(159, ticks);
		assertFalse(hold.tick(true), "once only");
		assertEquals(8, hold.total());
		assertEquals(8, hold.seconds());
	}

	@Test
	void whatWasDoneIsUndoneOnceTheyLeave() {
		Hold hold = new Hold(60);
		hold.begin();
		for (int i = 0; i < 30; i++) hold.tick(true);
		assertEquals(31, hold.done());
		for (int i = 0; i < 10; i++) hold.tick(false);
		assertEquals(21, hold.done());
		assertTrue(hold.isOn());
		for (int i = 0; i < 40; i++) hold.tick(false);
		assertFalse(hold.isOn());
		assertFalse(hold.tick(true), "it has to be begun again");
	}

	// ------------------------------------------------------------------------------------------------ the crate

	@Test
	void onlyOneHasIt() {
		Haul haul = new Haul();
		assertFalse(haul.isTaken());
		assertTrue(haul.take(ONE, 0));
		assertFalse(haul.take(OTHER, 100));
		assertFalse(haul.take(ONE, 100));
		assertEquals(ONE, haul.carrier());
	}

	@Test
	void whoeverPutItDownDoesNotTakeItAgainWithTheSameClickButOthersMay() {
		Haul haul = new Haul();
		haul.take(ONE, 0);
		haul.drop(50);
		assertNull(haul.carrier());
		assertTrue(haul.isTaken());
		assertFalse(haul.take(ONE, 60));
		assertTrue(haul.take(OTHER, 60));
		haul.drop(70);
		assertTrue(haul.take(ONE, 71));
		haul.drop(80);
		assertTrue(haul.take(ONE, 101));
	}

	@Test
	void onceBroughtNobodyTakesIt() {
		Haul haul = new Haul();
		haul.take(ONE, 0);
		haul.bring();
		assertTrue(haul.isBrought());
		assertNull(haul.carrier());
		assertFalse(haul.take(OTHER, 500));
	}

	@Test
	void twoGroupsComeAfterItAndTheSecondSoonerForWhoeverIsFast() {
		Haul haul = new Haul();
		haul.take(ONE, 0);
		assertEquals(0, haul.groups(1));
		for (int i = 0; i < Haul.FIRST; i++) haul.carry();
		assertEquals(1, haul.groups(0.9));
		assertEquals(2, haul.groups(0.4));
		for (int i = Haul.FIRST; i < Haul.SECOND; i++) haul.carry();
		assertEquals(2, haul.groups(1));
	}

	/** It lies on the ground when the world is opened again: whoever had it is not there. Time on the ground does not count. */
	@Test
	void afterAReloadNobodyHasItAndTheyAreNoLater() {
		Haul haul = new Haul();
		haul.take(ONE, 0);
		for (int i = 0; i < 150; i++) haul.carry();
		Haul again = new Haul(haul.isTaken(), haul.carried());
		assertNull(again.carrier());
		assertTrue(again.isTaken());
		for (int i = 0; i < 500; i++) again.carry();
		assertEquals(0, again.groups(1));
		assertTrue(again.take(ONE, 0));
		for (int i = 0; i < 50; i++) again.carry();
		assertEquals(1, again.groups(1));
	}

	// ------------------------------------------------------------------------------------------------ the captive

	@Test
	void enemiesAreAfterTheCaptiveHalfOfTheTime() {
		int after = 0, all = 0, turns = 0;
		for (int i = 0; i < 40; i++) {
			UUID enemy = new UUID(i * 0x9E3779B97F4A7C15L, i * 0xC2B2AE3D27D4EB4FL);
			boolean before = Captivity.isAfterThem(enemy, 0);
			for (long time = 0; time < 16_000; time += 10, all++) {
				boolean now = Captivity.isAfterThem(enemy, time);
				if (now) after++;
				if (now != before) turns++;
				before = now;
			}
		}
		assertEquals(0.5, after / (double) all, 0.08);
		assertTrue(turns > 40, "each of them changes their mind");
		assertTrue(turns < 40 * 100, "but not all the time");
	}

	// ------------------------------------------------------------------------------------------------ those who are betrayed

	@Test
	void onlyGoingOverToTheOtherSideIsABetrayal() {
		assertTrue(SquadRules.betrays(Side.SHIELD, Side.HYDRA));
		assertTrue(SquadRules.betrays(Side.HYDRA, Side.SHIELD));
		for (Side side : Side.values()) {
			assertFalse(SquadRules.betrays(side, Side.FREE));
			assertFalse(SquadRules.betrays(Side.FREE, side));
			assertFalse(SquadRules.betrays(side, side));
		}
	}

	@Test
	void theyComeWithinOneToThreeMinutes() {
		assertEquals(1000 + 1200, SquadRules.due(1000, 0));
		assertEquals(1000 + 3600, SquadRules.due(1000, 1));
		for (double luck = 0; luck <= 1; luck += 0.1) assertTrue(SquadRules.due(0, luck) >= 1200 && SquadRules.due(0, luck) <= 3600);
	}

	@Test
	void whoeverCameBackIsLeftAlone() {
		assertTrue(SquadRules.isWanted(Side.SHIELD, Side.HYDRA));
		assertFalse(SquadRules.isWanted(Side.SHIELD, Side.SHIELD));
		assertFalse(SquadRules.isWanted(Side.SHIELD, Side.FREE));
	}

	/** One squad for one betrayal: those who fell are not sent again, however often it is saved. */
	@Test
	void aSquadIsSentOnceAndRemembersWhoCame() {
		Squads.Squad squad = new Squads.Squad(UUID.randomUUID(), ONE, Side.SHIELD, 100, 0, 0, List.of());
		assertFalse(squad.isHere());
		for (int i = 0; i < SquadRules.COUNT; i++) squad = squad.with(new UUID(9, i), 6100);
		assertTrue(squad.isHere());
		assertEquals(SquadRules.COUNT, squad.sent());
		squad = squad.without(new UUID(9, 0));
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		Squads.Squad again = Squads.Squad.CODEC.parse(ops, Squads.Squad.CODEC.encodeStart(ops, squad).getOrThrow()).getOrThrow();
		assertEquals(squad, again);
		assertEquals(SquadRules.COUNT, again.sent());
		assertEquals(SquadRules.COUNT - 1, again.people().size());
	}
}
