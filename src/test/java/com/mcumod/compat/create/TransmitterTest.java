package com.mcumod.compat.create;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TransmitterTest {

	/** Refuses whatever joins twice, or leaves without being there. */
	private static final class Air implements Transmitter.Network<String, Object> {

		final Map<String, Object> there = new LinkedHashMap<>();
		int strength, told;

		@Override
		public Object join(String spot, int much) {
			assertTrue(there.isEmpty());
			Object link = new Object();
			there.put(spot, link);
			strength = much;
			told++;
			return link;
		}

		@Override
		public void change(String spot, Object link, int much) {
			assertEquals(there.get(spot), link);
			strength = much;
			told++;
		}

		@Override
		public void leave(String spot, Object link) {
			assertTrue(there.remove(spot, link));
		}
	}

	private final Air air = new Air();
	private final Transmitter<String, Object> transmitter = new Transmitter<>(air);

	@Test
	void nowhereUntilItIsSet() {
		transmitter.emit(null, 15);
		assertTrue(air.there.isEmpty());
		transmitter.leave();
		assertNull(transmitter.spot());
	}

	@Test
	void joinsOnceAndFollowsTheLevel() {
		transmitter.emit("a", 0);
		transmitter.emit("a", 7);
		assertEquals(7, air.strength);
		Object link = air.there.get("a");
		transmitter.emit(new String("a"), 7); // the same, said again: the network may have forgotten it
		assertEquals(3, air.told);
		assertEquals(1, air.there.size());
		assertSame(link, air.there.get("a"));
	}

	@Test
	void anotherFrequencyIsAnotherPlace() {
		transmitter.emit("a", 9);
		transmitter.emit("b", 9);
		assertTrue(air.there.containsKey("b"));
		assertFalse(air.there.containsKey("a"));
		assertEquals(9, air.strength);
		transmitter.emit(null, 9);
		assertTrue(air.there.isEmpty());
	}

	/** Set by hand, it leaves at once; then it may be broken before the relay has said anything again, or go to sleep and come back. */
	@Test
	void leavesNothingBehind() {
		transmitter.emit("a", 5);
		transmitter.leave();
		transmitter.leave();
		assertTrue(air.there.isEmpty());
		transmitter.emit("a", 5);
		assertEquals(1, air.there.size());
		assertEquals(5, air.strength);
		transmitter.leave();
		assertTrue(air.there.isEmpty());
	}
}
