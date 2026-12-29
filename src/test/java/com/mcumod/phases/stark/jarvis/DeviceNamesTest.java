package com.mcumod.phases.stark.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class DeviceNamesTest {

	@Test
	void nothingThatDoesNotShowGetsThrough() {
		assertEquals("Porte du hangar", DeviceNames.clean("  Porte \t du\n hangar "));
		assertEquals("Rouge", DeviceNames.clean("§cRou§lge§"));
		assertEquals("Porte", DeviceNames.clean("Po\u0000r\u200Bt\u202Ee"));
		// A sign put in the middle of a formatting code does not hide it.
		assertEquals("rouge", DeviceNames.clean("§\u0007crouge"));
		assertEquals("Atelier n°2", DeviceNames.clean("Atelier n°2"));
	}

	@Test
	void aNameNobodyCouldSayIsNone() {
		assertEquals("", DeviceNames.clean(""));
		assertEquals("", DeviceNames.clean("  §r "));
		assertEquals("", DeviceNames.clean("--- !?"));
	}

	@Test
	void aLongOneIsCutBetweenTwoCharacters() {
		assertEquals("a".repeat(32), DeviceNames.clean("a".repeat(50)));
		assertEquals("a".repeat(31), DeviceNames.clean("a".repeat(31) + "\uD83D\uDE80 b"));
		assertEquals("a".repeat(31), DeviceNames.clean("a".repeat(31) + " bcd"));
	}

	@Test
	void whatSoundsTheSameIsTheSame() {
		assertEquals(DeviceNames.key("Éclairage"), DeviceNames.key("eclairage"));
		assertEquals(DeviceNames.key("porte-avions"), DeviceNames.key("Porte Avions"));
	}

	@Test
	void aSecondOneTakesTheNextNumber() {
		assertEquals("Porte", DeviceNames.unique("Porte", Set.of()));
		assertEquals("Porte 2", DeviceNames.unique("Porte", Set.of("porte")));
		assertEquals("Porte 3", DeviceNames.unique("Porte", Set.of("porte", "porte 2")));
		assertEquals("Porte 3", DeviceNames.unique("Porte 2", Set.of("porte", "porte 2")));
		String cut = DeviceNames.unique("a".repeat(32), Set.of("a".repeat(32)));
		assertEquals("a".repeat(30) + " 2", cut);
		assertTrue(cut.length() <= DeviceNames.LENGTH);
	}
}
