package com.mcumod.phases.phase3.nidavellir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StarForgeTest {

	private final StarForge<String> forge = new StarForge<>();

	@BeforeEach
	void works() {
		forge.add("hammer", Map.of("uru", 5, "leather", 2), () -> "hammer");
		forge.add("axe", Map.of("uru", 5, "branch", 2), () -> "axe");
	}

	@Test
	void theMetalAloneDoesNotSayWhatItWillBe() {
		assertEquals(2, forge.possible(Map.of("uru", 5)).size());
		assertNull(forge.ready(Map.of("uru", 5)));
	}

	@Test
	void theHandleDoes() {
		assertEquals("axe", forge.possible(Map.of("branch", 1)).getFirst().name());
		assertFalse(forge.accepts(Map.of("branch", 1), "leather"));
		assertEquals("hammer", forge.ready(Map.of("uru", 5, "leather", 2)).name());
	}

	@Test
	void neverMoreThanNeeded() {
		assertTrue(forge.accepts(Map.of("uru", 4), "uru"));
		assertFalse(forge.accepts(Map.of("uru", 5), "uru"));
		assertFalse(forge.accepts(Map.of(), "dirt"));
	}
}
