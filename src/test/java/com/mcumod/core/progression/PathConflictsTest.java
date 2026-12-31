package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PathConflictsTest {

	private static final List<String> ALL = List.of("iron_man", "soldier", "thor", "hulk", "mystic", "agent", "panther", "spider", "ant_man", "loki", "octopus");

	@Test
	void sameBothWays() {
		for (String a : ALL) for (String b : ALL) assertEquals(PathConflicts.exclude(a, b), PathConflicts.exclude(b, a));
		for (String a : ALL) assertFalse(PathConflicts.exclude(a, a));
	}

	@Test
	void gammaLeavesRoomForNothingInTheBody() {
		assertEquals(List.of("iron_man", "loki", "octopus", "panther", "soldier", "spider", "thor"), PathConflicts.between(ALL, "hulk"));
	}

	@Test
	void theSerumGoesWithThorAndTheReactor() {
		assertFalse(PathConflicts.exclude("soldier", "thor"));
		assertFalse(PathConflicts.exclude("soldier", "iron_man"));
		assertTrue(PathConflicts.exclude("thor", "iron_man"));
	}

	@Test
	void spiderOrPanther() {
		assertEquals(List.of("panther"), PathConflicts.between(Set.of("panther", "soldier", "iron_man"), "spider"));
	}

	/** On any side and with any other power: only the beast has no patience for tricks. */
	@Test
	void greenMagicGoesWithAllButTheHulk() {
		assertEquals(List.of("hulk"), PathConflicts.between(ALL, "loki"));
	}

	/** A back with four arms has no room for the legs of the spider, nor for the beast. */
	@Test
	void theMechanicalArmsGoWithAllButTheHulkAndTheSpider() {
		assertEquals(List.of("hulk", "spider"), PathConflicts.between(ALL, "octopus"));
	}

	@Test
	void knowledgeAndGearGoWithEverything() {
		for (String free : List.of("mystic", "agent", "ant_man")) assertTrue(PathConflicts.between(ALL, free).isEmpty());
	}
}
