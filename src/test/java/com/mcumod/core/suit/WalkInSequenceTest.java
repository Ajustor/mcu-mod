package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.WalkInSequence.Phase;
import org.junit.jupiter.api.Test;

class WalkInSequenceTest {

	@Test
	void nobodyGoesThroughAClosedPlate() {
		for (Phase phase : new Phase[]{Phase.ENTER, Phase.LEAVE}) {
			for (int t = 0; t <= WalkInSequence.length(phase); t++) {
				float inside = WalkInSequence.inside(phase, t);
				if (inside > 0f && inside < 1f) assertEquals(1f, WalkInSequence.open(phase, t), phase + " at " + t);
			}
		}
	}

	@Test
	void startsAndEndsClosed() {
		for (Phase phase : new Phase[]{Phase.ENTER, Phase.LEAVE}) {
			assertEquals(0f, WalkInSequence.open(phase, 0));
			assertEquals(0f, WalkInSequence.open(phase, WalkInSequence.length(phase)));
		}
		assertEquals(0f, WalkInSequence.open(Phase.SHUT, WalkInSequence.length(Phase.SHUT)));
		assertEquals(1f, WalkInSequence.inside(Phase.ENTER, WalkInSequence.length(Phase.ENTER)));
		assertEquals(0f, WalkInSequence.inside(Phase.LEAVE, WalkInSequence.length(Phase.LEAVE)));
		assertTrue(WalkInSequence.inside(Phase.LEAVE, 0) == 1f);
	}
}
