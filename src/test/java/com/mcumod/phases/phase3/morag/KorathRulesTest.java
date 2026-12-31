package com.mcumod.phases.phase3.morag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.hela.entity.HelaRules;
import com.mcumod.phases.phase3.morag.KorathRules.Stage;
import com.mcumod.phases.phase3.morag.TempleWays.Place;
import com.mcumod.phases.story.entity.SkullRules;
import com.mcumod.phases.story.entity.Trooper;
import java.util.List;
import org.junit.jupiter.api.Test;

class KorathRulesTest {

	@Test
	void heIsBetweenTheRedSkullAndHela() {
		assertTrue(KorathRules.HEALTH > SkullRules.HEALTH && KorathRules.HEALTH < HelaRules.HEALTH);
		assertEquals(KorathRules.HEALTH, KorathRules.health(0));
		assertTrue(KorathRules.health(2) > KorathRules.health(1) && KorathRules.health(2) < 2 * KorathRules.health(1));
		assertTrue(KorathRules.LANDS <= 8 && KorathRules.LAST_CUT <= HelaRules.SWORD);
	}

	@Test
	void aBurstIsSeenComingAndEachShotCanBeMissed() {
		for (boolean second : new boolean[]{false, true}) {
			assertTrue(KorathRules.aims(second) >= 20);
			int shots = 0;
			for (int t = 0; t < 200; t++) {
				int shot = KorathRules.shot(t, second);
				if (shot < 0) continue;
				assertEquals(shots++, shot);
				for (int before = 0; before < KorathRules.SHOT_SET; before++) assertFalse(KorathRules.follows(t - before - 1, second), "at " + (t - before - 1));
			}
			assertEquals(KorathRules.SHOTS, shots);
			assertTrue(KorathRules.follows(0, second));
		}
	}

	/** At a run one leaves the place where he comes down before he is there. */
	@Test
	void hisLeapIsAvoided() {
		assertTrue((KorathRules.LEAP_SET + KorathRules.AIR) * 0.26 > KorathRules.LANDING + 0.3);
		assertTrue(KorathRules.crouches(true) > KorathRules.LEAP_SET);
		assertTrue(KorathRules.open(true) >= 40 && KorathRules.open(false) <= 60, "two to three seconds");
	}

	@Test
	void hisShieldGoesDownForLongerThanItIsUp() {
		assertFalse(KorathRules.shielded(-1));
		assertTrue(KorathRules.shielded(0) && KorathRules.shielded(KorathRules.SHIELD_UP - 1));
		assertFalse(KorathRules.shielded(KorathRules.SHIELD_UP));
		assertTrue(KorathRules.shielded(KorathRules.SHIELD_UP + KorathRules.SHIELD_DOWN));
		assertTrue(KorathRules.SHIELD_DOWN > KorathRules.SHIELD_UP);
	}

	@Test
	void hisBladesReachInFrontOfHimOnly() {
		assertTrue(KorathRules.lands(2, 1) && KorathRules.lands(0.2, -1));
		assertFalse(KorathRules.lands(2, 0) || KorathRules.lands(3.2, 1));
	}

	@Test
	void fromAfarTheRifleThenTheBlades() {
		assertEquals(Trooper.AIM, KorathRules.next(false, 0, 12, 0, true, 0, 0, false));
		assertEquals(Trooper.AIM, KorathRules.next(false, Trooper.AIM, 12, 0, true, 1, 0, false));
		assertEquals(KorathRules.DRAW, KorathRules.next(false, Trooper.AIM, 12, 0, true, 2, 0, false));
		assertEquals(KorathRules.DRAW, KorathRules.next(false, 0, 4, 0, true, 0, 0, false));
		assertEquals(KorathRules.CHASE, KorathRules.next(true, KorathRules.DRAW, 10, 0, true, 0, 0, false));
		assertEquals(KorathRules.SLASH, KorathRules.next(true, KorathRules.CHASE, 2, 0, true, 0, 0, false));
		assertEquals(KorathRules.CROUCH, KorathRules.next(true, KorathRules.SLASH, 4, 0, true, 0, 0, false));
		assertEquals(KorathRules.SLING, KorathRules.next(true, KorathRules.OPEN, 5, 0, true, 0, 1, false));
		assertNotEquals(KorathRules.SLING, KorathRules.next(true, KorathRules.OPEN, 5, 0, true, 0, 1, true));
	}

	/** Whoever hovers or swims over his head has not got rid of him. */
	@Test
	void whoeverIsOutOfReachIsShotAt() {
		for (int before : new int[]{0, Trooper.AIM, KorathRules.SLING}) for (int bursts = 0; bursts < 9; bursts++) assertEquals(Trooper.AIM, KorathRules.next(false, before, 4, 9, true, bursts, 0, true));
		for (int before : new int[]{0, KorathRules.CHASE, KorathRules.SLASH, KorathRules.OPEN}) assertEquals(KorathRules.SLING, KorathRules.next(true, before, 4, 9, true, 0, 0, true));
	}

	/** Never for ever at the same thing, whatever they do. */
	@Test
	void heNeverStandsAndWonders() {
		for (double away : new double[]{0.5, 2, 5, 9, 14, 30}) for (boolean clear : new boolean[]{true, false}) for (boolean second : new boolean[]{true, false}) {
			boolean blades = false;
			int before = 0, bursts = 0, leaps = 0, changes = 0;
			for (int i = 0; i < 40; i++) {
				int next = KorathRules.next(blades, before, away, 0, clear, bursts, leaps, second);
				switch (next) {
					case Trooper.AIM -> bursts++;
					case KorathRules.DRAW -> { blades = true; leaps = 0; changes++; }
					case KorathRules.SLING -> { blades = false; bursts = 0; changes++; }
					case KorathRules.CROUCH -> { leaps++; next = KorathRules.OPEN; }
					case KorathRules.CHASE -> assertNotEquals(KorathRules.CHASE, before);
					default -> { }
				}
				before = next;
			}
			assertTrue(changes < 30 && (changes > 0 || bursts > 9 || away < 3), away + " " + clear + ": " + changes);
		}
	}

	// ------------------------------------------------------------------------------------------------ when he comes

	@Test
	void theyComeThroughTheGateOnlyIfTheSeaLeavesItAlone() {
		assertEquals(Place.CAUSEWAY, KorathRules.entrances(Tide.LOW_AT + 10).getFirst());
		for (long time : new long[]{100, Tide.EBB_AT + 300, Tide.FLOOD_AT - 500, Tide.FLOOD_AT + 200}) {
			List<Place> all = KorathRules.entrances(time);
			assertEquals(Place.DOOR, all.getFirst(), "at " + time);
			assertTrue(all.stream().noneMatch(p -> p.isWet(Tide.HIGH)));
		}
		assertTrue(KorathRules.entrances(0).stream().allMatch(p -> p.outside));
	}

	@Test
	void whenTheyCome() {
		assertTrue(KorathRules.comes(false, true, false, false, false), "somebody takes it");
		assertTrue(KorathRules.comes(false, false, true, true, false), "somebody brings it back");
		assertTrue(KorathRules.comes(false, false, true, false, true), "somebody comes back for it");
		assertFalse(KorathRules.comes(false, false, false, true, true), "nobody took it from there");
		assertFalse(KorathRules.comes(false, false, true, false, false), "nobody has it, and it is not there");
		assertFalse(KorathRules.comes(true, true, true, true, true), "he was beaten");
	}

	@Test
	void theyGoWhenEverybodyHas() {
		assertEquals(Stage.COMES, KorathRules.after(Stage.COMES, 10, true, 0, false, 5));
		assertEquals(Stage.FIGHT, KorathRules.after(Stage.COMES, 10, true, 0, true, 5));
		assertEquals(Stage.FIGHT, KorathRules.after(Stage.COMES, KorathRules.COMES_IN, true, 0, false, 5));
		assertEquals(Stage.LEAVES, KorathRules.after(Stage.COMES, 10, false, KorathRules.DESERTED, false, 5));
		assertEquals(Stage.FIGHT, KorathRules.after(Stage.FIGHT, 9999, false, KorathRules.DESERTED - 1, false, 1));
		assertEquals(Stage.LEAVES, KorathRules.after(Stage.FIGHT, 10, false, KorathRules.DESERTED, false, 1));
		assertEquals(Stage.LEAVES, KorathRules.after(Stage.LEAVES, 9999, false, 0, false, 1));
		assertEquals(Stage.AWAY, KorathRules.after(Stage.LEAVES, 1, false, 0, false, 0));
	}

	@Test
	void theyRunAwayFromEverybodyNotPastThem() {
		// In the hall, somebody by the way out: through the gate.
		assertFalse(List.of(Place.DOOR, Place.CORNER).contains(KorathRules.exit(0, 65, -50, List.of(new double[]{30, 65, -45}), Tide.LOW)));
		assertEquals(Place.DOOR, KorathRules.exit(0, 65, -50, List.of(new double[]{0, 52, -10}), Tide.LOW));
		// Nobody runs into the high sea.
		assertFalse(KorathRules.exit(0, 65, -50, List.of(new double[]{0, 65, -70}), Tide.HIGH).isWet(Tide.HIGH));
	}

	@Test
	void hisGroundsEndWhereShipsComeDown() {
		for (Place one : Place.values()) assertTrue(KorathRules.isInGrounds(one.x, one.y, one.z), one.name());
		assertTrue(KorathRules.isInGrounds(MoragLand.LAND_X, MoragLand.SHORE, MoragLand.LAND_Z + MoragLand.PAD));
		assertFalse(KorathRules.isInGrounds(0, 66, 140) || KorathRules.isInGrounds(-80, 66, 20) || KorathRules.isInGrounds(0, 200, 0));
		assertTrue(KorathRules.isInTemple(0, 65, -73) && KorathRules.isInTemple(12, 52, -18));
		assertFalse(KorathRules.isInTemple(0, 66, 80) || KorathRules.isInTemple(0, 100, -50));
	}

	@Test
	void aStageIsReadAsItWasWritten() {
		for (Stage one : Stage.values()) assertEquals(one, Stage.of(one.word()));
		assertEquals(Stage.AWAY, Stage.of("something else"));
	}
}
