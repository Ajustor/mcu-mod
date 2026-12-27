package com.mcumod.phases.phase2.stone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class StonesLedgerTest {

	private static StonesLedger.Seen at(String who, int x) {
		return new StonesLedger.Seen(who, "minecraft:overworld", x, 64, 0);
	}

	@Test
	void foundUntilItIsLost() {
		StonesLedger ledger = StonesLedger.EMPTY.with(3, at("Tony", 0));
		assertTrue(ledger.isFound(3));
		assertFalse(ledger.isFound(1));
		assertFalse(ledger.without(3).isFound(3));
		assertSame(ledger, ledger.without(1));
	}

	@Test
	void aFewStepsAreNotWorthWritingDown() {
		StonesLedger ledger = StonesLedger.EMPTY.with(3, at("Tony", 0));
		assertSame(ledger, ledger.with(3, at("Tony", 5)));
		assertNotSame(ledger, ledger.with(3, at("Tony", 50)));
		assertEquals("Steve", ledger.with(3, at("Steve", 1)).seen().get(3).who());
		assertEquals(1, ledger.moved(3, at("Tony", 1)).seen().get(3).x());
	}

	@Test
	void savedAndReadAgain() {
		StonesLedger ledger = StonesLedger.EMPTY.with(0, at("Tony", 7)).with(5, at("", -3));
		var json = StonesLedger.CODEC.encodeStart(JsonOps.INSTANCE, ledger).getOrThrow();
		assertEquals(ledger, StonesLedger.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
	}
}
