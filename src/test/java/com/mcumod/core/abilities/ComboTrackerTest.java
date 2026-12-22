package com.mcumod.core.abilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ComboTrackerTest {

	private static final AbilityId A = AbilityId.mcu("combo_a");
	private static final AbilityId B = AbilityId.mcu("combo_b");
	private static final AbilityId AB = AbilityId.mcu("combo_ab");
	private static final AbilityId AAB = AbilityId.mcu("combo_aab");
	private ComboTracker tracker;

	@BeforeEach
	void setUp() {
		tracker = new ComboTracker();
		tracker.register(new AbilityCombo(List.of(A, B), 20, AB));
		tracker.register(new AbilityCombo(List.of(A, A, B), 20, AAB));
	}

	@Test
	void sequenceInTimeTriggersOnce() {
		assertTrue(tracker.cast("p", A, 0).isEmpty());
		assertEquals(Optional.of(AB), tracker.cast("p", B, 20));
		assertTrue(tracker.cast("p", B, 21).isEmpty());
	}

	@Test
	void tooSlowOrWrongOrderDoesNothing() {
		tracker.cast("p", A, 0);
		assertTrue(tracker.cast("p", B, 21).isEmpty());
		assertTrue(tracker.cast("p", A, 22).isEmpty());
	}

	@Test
	void longestComboWinsAndCastersAreSeparate() {
		tracker.cast("p", A, 0);
		tracker.cast("p", A, 5);
		assertTrue(tracker.cast("q", B, 6).isEmpty());
		assertEquals(Optional.of(AAB), tracker.cast("p", B, 10));
	}

	@Test
	void aComboCannotFeedItself() {
		assertThrows(IllegalArgumentException.class, () -> new AbilityCombo(List.of(A, AB), 20, AB));
	}
}
