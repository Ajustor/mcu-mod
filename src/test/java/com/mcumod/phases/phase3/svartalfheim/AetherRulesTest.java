package com.mcumod.phases.phase3.svartalfheim;

import static com.mcumod.phases.phase3.svartalfheim.AetherRules.answer;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcumod.phases.phase3.svartalfheim.AetherRules.Answer;
import org.junit.jupiter.api.Test;

class AetherRulesTest {

	@Test
	void anOrbTakesItAndBareHandsAreWarned() {
		assertEquals(Answer.SEALED, answer(false, false, false, true, false));
		assertEquals(Answer.SEALED, answer(false, false, false, true, true));
		assertEquals(Answer.WARNED, answer(false, false, false, false, false));
		assertEquals(Answer.BARE, answer(false, false, false, false, true));
	}

	@Test
	void thereIsOnlyOneAndItsGuardKeepsIt() {
		for (boolean orb : new boolean[] {false, true}) for (boolean crouches : new boolean[] {false, true}) {
			assertEquals(Answer.GONE, answer(true, false, false, orb, crouches));
			assertEquals(Answer.GONE, answer(true, true, false, orb, crouches));
			assertEquals(Answer.GUARDED, answer(false, true, false, orb, crouches));
		}
	}

	@Test
	void whoeverBuildsIsRefusedNothing() {
		assertEquals(Answer.BARE, answer(true, true, true, false, false));
		assertEquals(Answer.SEALED, answer(true, true, true, true, false));
	}
}
