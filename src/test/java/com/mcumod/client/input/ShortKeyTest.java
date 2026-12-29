package com.mcumod.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShortKeyTest {

	@Test
	void whatTellsAKeyFromItsNeighboursStays() {
		assertEquals("R", ShortKey.of("R"));
		assertEquals("Space", ShortKey.of("Space"));
		assertEquals("Key 1", ShortKey.of("Keypad 1"));
		assertEquals("Key 2", ShortKey.of("Keypad 2"));
		assertEquals("Ke 10", ShortKey.of("Keypad 10"));
		assertEquals("But 4", ShortKey.of("Button 4"));
		assertEquals("Backs", ShortKey.of("Backspace"));
		assertEquals("Left", ShortKey.of("Left Shift"));
	}
}
