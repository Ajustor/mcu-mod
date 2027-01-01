package com.mcumod.phases;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class StartChoicesTest {

	private static final List<String> ALL = List.of("iron_man", "soldier", "thor", "hulk", "mystic", "agent", "panther", "spider", "ant_man", "octopus", "loki", "chaos", "cosmic");

	@Test
	void fiveOfThemAndAnOrdinaryHuman() {
		List<String> open = StartChoices.open(ALL, false);
		assertEquals(List.of("iron_man", "soldier", "hulk", "mystic", "panther"), open);
		assertTrue(StartChoices.allows(open, ""));
		assertTrue(StartChoices.allows(open, "hulk"));
		for (String path : List.of("thor", "agent", "spider", "ant_man", "octopus", "loki", "chaos", "cosmic", "nobody")) assertFalse(StartChoices.allows(open, path), path);
	}

	@Test
	void theMarkIComesOnceAndAtTheStart() {
		assertTrue(StartChoices.withSuit(true, false));
		assertFalse(StartChoices.withSuit(true, true), "given up, then chosen again");
		assertFalse(StartChoices.withSuit(false, false), "Iron Man later in the game");
		assertFalse(StartChoices.withSuit(false, true));
	}

	@Test
	void orAllOfThem() {
		List<String> open = StartChoices.open(ALL, true);
		assertEquals(ALL, open);
		assertFalse(StartChoices.allows(open, "nobody"));
	}
}
