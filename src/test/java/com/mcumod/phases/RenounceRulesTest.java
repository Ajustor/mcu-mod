package com.mcumod.phases;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.attachment.HeroProfile;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import com.mcumod.phases.RenounceRules.Obstacle;
import com.mcumod.phases.phase1.ability.HulkAbilities;
import com.mcumod.phases.phase2.ability.MysticAbilities;
import com.mcumod.phases.story.StoryProgress;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RenounceRulesTest {

	private static final String SERUM = "mcu:flawed_serum";

	@Test
	void nothingInTheWay() {
		assertNull(RenounceRules.first(HeroProfile.IRON_MAN, one -> false));
	}

	/** The fight comes first: it is over by itself, the rest is up to them. */
	@Test
	void oneReasonIsToldTheFightFirst() {
		assertSame(Obstacle.FIGHTING, RenounceRules.first(HeroProfile.IRON_MAN, one -> true));
		assertSame(Obstacle.RIDING, RenounceRules.first(HulkAbilities.PATH, EnumSet.of(Obstacle.AIR, Obstacle.RIDING)::contains));
		assertSame(Obstacle.AIR, RenounceRules.first(HulkAbilities.PATH, EnumSet.of(Obstacle.AIR)::contains));
	}

	/** Each of the others holds whatever the power is. */
	@Test
	void aSuitOnlyHoldsItsReactorAndTheMirrorItsSorcerer() {
		for (Obstacle one : Obstacle.values()) {
			boolean suit = one == Obstacle.SUIT, mirror = one == Obstacle.MIRROR;
			assertEquals(suit || !mirror ? one : null, RenounceRules.first(HeroProfile.IRON_MAN, there -> there == one));
			assertEquals(suit ? null : one, RenounceRules.first(MysticAbilities.PATH, there -> there == one));
			assertEquals(suit || mirror ? null : one, RenounceRules.first(HulkAbilities.PATH, there -> there == one));
		}
	}

	@Test
	void everyReasonHasItsOwnWords() {
		assertEquals(Obstacle.values().length, Arrays.stream(Obstacle.values()).map(Obstacle::key).distinct().count());
	}

	/** Two clicks of one gesture never do it. */
	@Test
	void notByADoubleClick() {
		assertFalse(RenounceRules.isArmed(0));
		assertFalse(RenounceRules.isArmed(500));
		assertTrue(RenounceRules.isArmed(RenounceRules.ARMED_AFTER));
	}

	/** Once in a life, then once more each time that power is given up, however often one asks. */
	@Test
	void whatIsGivenOnceIsGivenAgain() {
		StoryProgress progress = StoryProgress.NEW;
		assertTrue(progress.mayBeGiven(SERUM));
		progress = progress.given(SERUM);
		assertFalse(progress.mayBeGiven(SERUM));
		assertEquals(1, progress.deed("given:" + SERUM));

		progress = progress.again(SERUM).again(SERUM);
		assertTrue(progress.mayBeGiven(SERUM));
		progress = progress.given(SERUM);
		assertFalse(progress.mayBeGiven(SERUM));
	}

	/** Given up by somebody who never had it from anyone: one is still theirs, not two. */
	@Test
	void nothingIsSavedUp() {
		StoryProgress progress = StoryProgress.NEW.again(SERUM).given(SERUM);
		assertFalse(progress.mayBeGiven(SERUM));
	}

	/** Games saved before one could give a power up. */
	@Test
	void anOldSaveIsNotGivenItTwice() {
		assertFalse(new StoryProgress(Map.of("given:" + SERUM, 1), Set.of(), Map.of(), false).mayBeGiven(SERUM));
	}

	/** The other powers, the worth of the hero and what was learnt stay. */
	@Test
	void theRestIsUntouched() {
		HeroProfile left = new HeroProfile(Set.of("thor", "agent"), false, 40).without("thor");
		assertEquals(new HeroProfile(Set.of("agent"), false, 40), left);
		HeroProgress red = new HeroProgress(Map.of(Serum.PATH, 300), Map.of("anything", 2), List.of(), Set.of("book"), Serum.FLAWED);
		assertEquals(red, red.inject(Serum.FLAWED), "the same serum again finds everything as it was");
	}
}
