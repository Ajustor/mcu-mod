package com.mcumod.phases.phase3.svartalfheim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.svartalfheim.WatchRules.Facts;
import com.mcumod.phases.phase3.svartalfheim.WatchRules.Next;
import com.mcumod.phases.phase3.svartalfheim.WatchRules.Stage;
import org.junit.jupiter.api.Test;

class WatchRulesTest {

	/** A fight like any other. */
	private static Facts at(Stage stage, int clock) {
		return new Facts(stage, clock, false, false, true, false, true, 0, 0);
	}

	@Test
	void heComesOnceForAStoneThatIsThere() {
		assertTrue(WatchRules.comes(true, true, false, false, false));
		assertFalse(WatchRules.comes(false, true, false, false, false), "somebody has it");
		assertFalse(WatchRules.comes(true, false, false, false, false), "it does not show yet");
		assertFalse(WatchRules.comes(true, true, true, false, false), "he fell");
		assertFalse(WatchRules.comes(true, true, false, true, false), "he is there");
		assertFalse(WatchRules.comes(true, true, false, false, true), "a peaceful world");
	}

	@Test
	void nobodyTakesItBetweenTwoStages() {
		for (Stage stage : Stage.values()) assertTrue(WatchRules.guards(stage, 0));
		assertTrue(WatchRules.guards(Stage.FALLEN, WatchRules.RETURNS - 1));
		assertFalse(WatchRules.guards(Stage.FALLEN, WatchRules.RETURNS));
		assertTrue(WatchRules.guards(Stage.LEAVES, 5000));
	}

	@Test
	void theyLandThenTheyFight() {
		assertEquals(Next.STAY, WatchRules.next(at(Stage.COMES, 200)));
		assertEquals(Next.FIGHT, WatchRules.next(new Facts(Stage.COMES, 300, true, false, true, false, true, 0, 0)));
	}

	@Test
	void aFightLastsAsLongAsSomebodyIsThere() {
		assertEquals(Next.STAY, WatchRules.next(at(Stage.FIGHT, 100000)));
		assertEquals(Next.STAY, WatchRules.next(new Facts(Stage.FIGHT, 9, false, false, true, false, true, WatchRules.DESERTED - 1, 0)));
		assertEquals(Next.LEAVE, WatchRules.next(new Facts(Stage.FIGHT, 9, false, false, true, false, true, WatchRules.DESERTED, 0)));
		// Nobody is there to see the ship.
		assertEquals(Next.VANISH, WatchRules.next(new Facts(Stage.FIGHT, 9, false, false, false, false, true, WatchRules.DESERTED, 0)));
	}

	@Test
	void withoutTheStoneOrWithoutHimThereIsNothingToGuard() {
		assertEquals(Next.LEAVE, WatchRules.next(new Facts(Stage.FIGHT, 9, false, false, true, false, false, 0, 0)));
		assertEquals(Next.VANISH, WatchRules.next(new Facts(Stage.FIGHT, 9, false, false, true, false, true, 0, WatchRules.MISSING)));
	}

	@Test
	void everythingEndsAtOnceInAPeacefulWorld() {
		for (Stage stage : Stage.values()) assertEquals(Next.VANISH, WatchRules.next(new Facts(stage, 1, false, false, true, true, true, 0, 0)));
	}

	@Test
	void whatIsInTheAirDoesNotOutliveTheWorldBeingClosed() {
		for (Stage stage : Stage.values()) assertEquals(stage == Stage.FIGHT, WatchRules.resumes(stage));
	}

	@Test
	void helpComesOnceEvenIfTheWorldIsClosedMeanwhile() {
		assertEquals(0, WatchRules.called(0, 184));
		assertEquals(1, WatchRules.called(1, 184));
		assertEquals(1, WatchRules.called(183, 184), "the ship was in the sky: it is no longer there");
		assertEquals(-1, WatchRules.called(184, 184), "they are on their way down, and saved");
		assertEquals(-1, WatchRules.called(260, 184));
		assertEquals(-1, WatchRules.called(-1, 184));
	}

	@Test
	void theyLeaveOnceAllAreAboardAndTheStoneIsBack() {
		for (Stage stage : new Stage[]{Stage.LEAVES, Stage.FALLEN}) {
			assertEquals(Next.STAY, WatchRules.next(at(stage, WatchRules.RETURNS + 1)));
			assertEquals(Next.STAY, WatchRules.next(new Facts(stage, WatchRules.RETURNS, false, true, true, false, true, 0, 0)));
			assertEquals(Next.VANISH, WatchRules.next(new Facts(stage, WatchRules.RETURNS + 1, false, true, true, false, true, 0, 0)));
			assertEquals(Next.VANISH, WatchRules.next(at(stage, WatchRules.LONGEST + 1)), "never for ever");
		}
	}
}
