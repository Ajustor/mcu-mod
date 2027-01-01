package com.mcumod.assistant.mind;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PendingTest {

	private final Pending<String> pending = new Pending<>();

	@Test
	void takenOnce() {
		assertNull(pending.take());
		pending.offer("fly", "earth");
		assertTrue(pending.isWaiting());
		assertEquals("fly", pending.take());
		assertFalse(pending.isWaiting());
		assertNull(pending.take());
	}

	@Test
	void onlyTheLastOne() {
		pending.offer("fly", "earth");
		pending.offer("land", "earth");
		assertEquals("land", pending.take());
		assertNull(pending.take());
		pending.offer("fly", "earth");
		pending.drop();
		assertNull(pending.take());
	}

	@Test
	void notForEver() {
		pending.offer("fly", "earth");
		for (int i = 0; i < 1000; i++) pending.tick("earth", false); // still being said
		for (int i = 1; i < Pending.PATIENCE; i++) pending.tick("earth", true);
		assertTrue(pending.isWaiting());
		pending.tick("earth", true);
		assertFalse(pending.isWaiting());
		pending.offer("land", "earth");
		pending.tick("earth", true);
		assertTrue(pending.isWaiting(), "its own time, not what was left of the other's");
	}

	@Test
	void notInAnotherWorld() {
		pending.offer("fly", "earth");
		pending.tick("nether", false);
		assertNull(pending.take());
	}
}
