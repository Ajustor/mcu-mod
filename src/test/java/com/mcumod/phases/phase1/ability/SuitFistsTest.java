package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SuitFistsTest {

	private static final Set<SuitPart> CHEST = Set.of(SuitPart.TORSO, SuitPart.RIGHT_ARM, SuitPart.LEFT_ARM, SuitPart.RIGHT_GLOVE, SuitPart.LEFT_GLOVE);

	private static double bare(SuitDefinition suit) {
		return SuitFists.strength(suit, CHEST, true, true);
	}

	@Test
	void theFirstSixThenTheOthers() {
		for (SuitDefinition suit : Phase1Suits.FIRST_SIX) assertEquals(4, bare(suit), suit.id());
		assertEquals(6, bare(Phase1Suits.MARK_VII));
		assertEquals(6, bare(Phase2Suits.MARK_43));
	}

	@Test
	void onlyWithABareHandAndAReactorThatGives() {
		assertEquals(0, SuitFists.strength(Phase1Suits.MARK_VII, CHEST, false, true));
		assertEquals(0, SuitFists.strength(Phase1Suits.MARK_VII, CHEST, true, false));
	}

	@Test
	void somethingToHitWithAndTheTorsoBehindIt() {
		assertEquals(0, SuitFists.strength(Phase2Suits.MARK_42, Set.of(SuitPart.TORSO, SuitPart.LEFT_ARM, SuitPart.LEFT_GLOVE), true, true));
		assertEquals(0, SuitFists.strength(Phase2Suits.MARK_42, Set.of(SuitPart.RIGHT_GLOVE), true, true));
		assertEquals(6, SuitFists.strength(Phase2Suits.MARK_42, Set.of(SuitPart.TORSO, SuitPart.RIGHT_GLOVE), true, true));
	}

	@Test
	void theGreaterStrengthCounts() {
		assertEquals(0, SuitFists.beyond(6, 9), "the frame of the Hulkbuster");
		assertEquals(3, SuitFists.beyond(6, 3), "the serum");
		assertEquals(4, SuitFists.beyond(4, 0));
	}
}
