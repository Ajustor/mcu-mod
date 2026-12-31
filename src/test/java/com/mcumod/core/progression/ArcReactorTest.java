package com.mcumod.core.progression;

import static com.mcumod.core.progression.ArcReactor.NANOTECH;
import static com.mcumod.core.progression.ArcReactor.NEW_ELEMENT;
import static com.mcumod.core.progression.ArcReactor.PALLADIUM;
import static com.mcumod.core.progression.ArcReactor.REFINED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The one in the chest and the one in the suit. */
class ArcReactorTest {

	private static final ReactorCells STORES = new ReactorCells(3, 0, 0);

	@Test
	void theBestOfTheTwoCounts() {
		assertEquals(NEW_ELEMENT, ArcReactor.best(REFINED, NEW_ELEMENT));
		assertEquals(NEW_ELEMENT, ArcReactor.best(NEW_ELEMENT, REFINED));
		assertEquals(PALLADIUM, ArcReactor.best(null, PALLADIUM));
		assertEquals(PALLADIUM, ArcReactor.best(PALLADIUM, null));
		assertNull(ArcReactor.best(null, null));
	}

	@Test
	void neverBothAtOnce() {
		assertEquals(ReactorCells.NONE.worth(PALLADIUM), ArcReactor.worth(PALLADIUM, ReactorCells.NONE, PALLADIUM));
		assertEquals(ReactorCells.NONE.worth(NANOTECH), ArcReactor.worth(REFINED, ReactorCells.NONE, NANOTECH));
	}

	@Test
	void whatWasAddedToTheirOwnIsWorthNothingWithThatOfASuit() {
		assertEquals(ReactorCells.NONE.worth(NEW_ELEMENT), ArcReactor.worth(null, STORES, NEW_ELEMENT));
		assertEquals(STORES.worth(PALLADIUM), ArcReactor.worth(PALLADIUM, STORES, null));
		// A better one in the suit never makes anything dearer than it was without, and three cells are not worth the next reactor.
		for (ArcReactor suit : ArcReactor.values()) assertTrue(ArcReactor.worth(PALLADIUM, STORES, suit) >= STORES.worth(PALLADIUM), suit.id);
		assertTrue(STORES.worth(PALLADIUM) < ReactorCells.NONE.worth(REFINED));
	}

	@Test
	void aSuitGivesThePathBackAndTeachesNothing() {
		assertTrue(ArcReactor.reopens(true, PALLADIUM, false, Set.of()));
		assertFalse(ArcReactor.reopens(false, NANOTECH, false, Set.of()), "never followed it");
		assertFalse(ArcReactor.reopens(true, null, false, Set.of()), "no reactor in what they wear");
		assertFalse(ArcReactor.reopens(true, NANOTECH, true, Set.of()), "not in a body that was built");
	}

	@Test
	void aPowerThatDoesNotGoWithItKeepsItClosed() {
		for (String other : List.of("thor", "hulk")) assertFalse(ArcReactor.reopens(true, NANOTECH, false, Set.of("agent", other)), other);
		assertTrue(ArcReactor.reopens(true, PALLADIUM, false, Set.of("soldier", "mystic", "ant_man")));
		assertTrue(ArcReactor.reopens(true, PALLADIUM, false, Set.of("iron_man")), "its own does not");
	}

	@Test
	void aReactorOfALaterVersionIsTheBestThereIs() {
		assertEquals(NANOTECH, ArcReactor.at(12));
		assertEquals(PALLADIUM, ArcReactor.at(-1));
	}
}
