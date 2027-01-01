package com.mcumod.phases.symbiote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mcumod.core.abilities.ActionSlot;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class SymbioteBondTest {

	private static SymbioteBond read(String json) {
		return SymbioteBond.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
	}

	@Test
	void oneFromBeforeThereWereStrainsIsVenom() {
		assertEquals(new SymbioteBond(40, 2, "venom"), read("{\"food\":40,\"greedy\":2}"));
	}

	@Test
	void itIsReadAsItWasWritten() {
		SymbioteBond bond = new SymbioteBond(12.5f, 3, "carnage");
		assertEquals(bond, SymbioteBond.CODEC.parse(JsonOps.INSTANCE, SymbioteBond.CODEC.encodeStart(JsonOps.INSTANCE, bond).getOrThrow()).getOrThrow());
	}

	@Test
	void aStrainNobodyKnowsIsVenom() {
		assertEquals(Strain.VENOM, Strain.byId("?"));
		assertEquals(Strain.CARNAGE, Strain.byId("carnage"));
	}

	@Test
	void venomHasSomethingOnAllKeysButTheSixth() {
		for (ActionSlot key : ActionSlot.keys().subList(0, 5)) assertNotNull(Strain.VENOM.powers().get(key));
		assertTrue(Strain.CARNAGE.powers().isEmpty());
	}
}
