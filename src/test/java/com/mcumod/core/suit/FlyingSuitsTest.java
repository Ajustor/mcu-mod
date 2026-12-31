package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.phases.phase1.ability.IronManAbilities;
import com.mcumod.phases.phase1.item.Phase1Suits;
import com.mcumod.phases.phase2.item.Phase2Suits;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Which suits fly, and that no key of theirs does it. Those of the third phase need the game: see the scene {@code controls}. */
class FlyingSuitsTest {

	@Test
	void theyFlyWithoutAKey() {
		for (SuitDefinition suit : List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_IV, Phase1Suits.MARK_VI,
				Phase1Suits.MARK_VII, Phase1Suits.MARK_VIII, Phase1Suits.MARK_IX, Phase1Suits.MARK_X, Phase2Suits.MARK_42, Phase2Suits.MARK_43, Phase2Suits.HULKBUSTER)) {
			assertTrue(suit.flies(), suit.id());
			assertNull(suit.abilities().get(ActionSlot.UTILITY), suit.id());
			assertEquals(IronManAbilities.REPULSOR, suit.abilities().get(ActionSlot.PRIMARY), suit.id());
		}
	}

	@Test
	void onlyTheOneMadeInACaveHasNothingInItsHelmet() {
		assertTrue(Phase1Suits.MARK_I.crude() && Phase1Suits.MARK_I.isPowered());
		for (SuitDefinition suit : List.of(Phase1Suits.PROTOTYPE_RIG, Phase1Suits.MARK_II, Phase1Suits.MARK_III, Phase1Suits.MARK_V, Phase1Suits.MARK_VII, Phase2Suits.MARK_42, Phase2Suits.HULKBUSTER)) {
			assertFalse(suit.crude(), suit.id());
		}
	}

	@Test
	void theOthersStayOnTheGround() {
		for (SuitDefinition suit : List.of(Phase1Suits.MARK_I, Phase1Suits.MARK_V, Phase2Suits.CLOAK)) {
			assertFalse(suit.flies(), suit.id());
			assertFalse(suit.abilities().containsValue(AbilityId.mcu("hover_assist")), suit.id());
		}
		assertEquals(IronManAbilities.ROCKET_JUMP, Phase1Suits.MARK_I.abilities().get(ActionSlot.UTILITY), "a jump, not a flight");
	}
}
