package com.mcumod.phases.hela;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mcumod.phases.hela.RagnarokRules.Stage;
import com.mcumod.phases.hela.RagnarokRules.Wave;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RagnarokRulesTest {

	@Test
	void moreOfThemComeForMorePlayers() {
		for (int wave = 1; wave <= RagnarokRules.LAST; wave++) {
			assertTrue(RagnarokRules.wave(wave, 1).size() >= 6, "wave " + wave);
			assertTrue(RagnarokRules.wave(wave, 2).size() > RagnarokRules.wave(wave, 1).size());
			assertTrue(RagnarokRules.wave(wave, 1).archers() > 0, "archers in each");
		}
		assertEquals(RagnarokRules.wave(RagnarokRules.LAST, 1), RagnarokRules.wave(99, 0));
	}

	@Test
	void neverMoreAtOnceThanTheServerBears() {
		assertTrue(RagnarokRules.cap(1, 10) >= 8);
		assertTrue(RagnarokRules.cap(20, 10) <= 26);
		assertTrue(RagnarokRules.cap(4, 45) < RagnarokRules.cap(4, 10));
	}

	@Test
	void theLastWaveWaitsForFenris() {
		assertFalse(RagnarokRules.over(0, 5000, true));
		assertTrue(RagnarokRules.over(1, 10, false));
		assertFalse(RagnarokRules.over(4, 10, false));
		assertTrue(RagnarokRules.over(4, RagnarokRules.LONGEST, false), "those who hide do not hold it up");
	}

	@Test
	void theObservatoryFallsAndMends() {
		assertEquals(0, RagnarokRules.strike(1, 5));
		assertEquals(RagnarokRules.GATE, RagnarokRules.mend(RagnarokRules.GATE - 3));
		// Three of them at its door leave the time to come back from the other end.
		assertTrue(RagnarokRules.GATE / 3 * 44 / 20 > 60, "seconds");
	}

	@Test
	void whoeverHeldTheBridgeGoesOnFromThere() {
		assertEquals(Stage.THRONE, RagnarokRules.first(true, false));
		assertEquals(Stage.NOTICE, RagnarokRules.first(true, true));
		assertEquals(Stage.NOTICE, RagnarokRules.first(false, false));
	}

	@Test
	void theSkyTurnsWithoutAJump() {
		for (Embers.Phase phase : Embers.Phase.values()) {
			Embers one = new Embers(phase, 100);
			for (int t = 0; t < 400; t++) {
				assertTrue(Math.abs(one.strength(101 + t) - one.strength(100 + t)) < 0.05f, phase + " at " + t);
				assertTrue(Math.abs(one.red(101 + t) - one.red(100 + t)) < 0.05f, phase + " at " + t);
			}
		}
		assertEquals(0, new Embers(Embers.Phase.RISING, 0).strength(0));
		assertEquals(1, new Embers(Embers.Phase.RISING, 0).strength(Stage.NOTICE.lasts()));
		assertEquals(0, new Embers(Embers.Phase.FADING, 0).strength(Stage.SETTLING.lasts()));
	}

	@Test
	void itIsSavedAsItIs() {
		RagnarokState state = new RagnarokState(Stage.WAVES, 12, 3, 9, new Wave(2, 1), List.of(UUID.randomUUID(), UUID.randomUUID()), Optional.of(UUID.randomUUID()), true, 61, 4);
		JsonElement json = RagnarokState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
		assertEquals(state, RagnarokState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(Stage.SETTLING, Stage.of("something newer"));
	}
}
