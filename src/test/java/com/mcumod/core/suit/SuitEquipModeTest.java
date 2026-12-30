package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** How the suits go on. Those of the third phase need the game: see the scene {@code platform:hand}. */
class SuitEquipModeTest {

	private static final List<SuitDefinition> ALL = List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_V,
			Phase1Suits.MARK_VI, Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase2Suits.HULKBUSTER, Phase2Suits.CLOAK);

	private static List<SuitDefinition> which(Predicate<SuitDefinition> what) {
		return ALL.stream().filter(what).toList();
	}

	@Test
	void onlyThePlatformPutsOnTheFirstOnesButTheMarkI() {
		assertEquals(List.of(Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_VI), which(SuitDefinition::isStationOnly));
	}

	@Test
	void theMarkIGoesOnByHand() {
		assertEquals(List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_I, Phase2Suits.CLOAK), which(SuitDefinition::isByHand));
		assertFalse(Phase1Suits.MARK_I.isCarrierOnly() || Phase1Suits.MARK_I.isAutonomous());
	}

	@Test
	void andHasPlatesAllTheSame() {
		assertEquals(List.of(Phase1Suits.PROTOTYPE_RIG, Phase2Suits.CLOAK), which(suit -> !suit.equipMode().isPlated()));
	}
}
