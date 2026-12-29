package com.mcumod.client.assistant.voice;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EarTest {

	/** As the library writes it. */
	@Test
	void knowsWhenNothingIsBeingSaid() {
		assertTrue(Ear.isNothing("{\"text\": \"\"}"));
		assertTrue(Ear.isNothing("{\n  \"partial\" : \"\"\n}"));
		assertFalse(Ear.isNothing("{\n  \"partial\" : \"attaque\"\n}"));
	}
}
