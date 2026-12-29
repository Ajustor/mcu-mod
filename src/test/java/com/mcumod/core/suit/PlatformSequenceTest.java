package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.core.suit.PlatformSequence.Manner;
import com.mcumod.core.suit.PlatformSequence.Phase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlatformSequenceTest {

	private static List<SuitPiece> run(Phase phase, Manner manner) {
		PlatformSequence clock = new PlatformSequence();
		assertTrue(clock.start(phase, manner));
		List<SuitPiece> moved = new ArrayList<>();
		for (int i = 0; i < manner.ticks(); i++) {
			assertFalse(clock.isComplete());
			for (SuitPiece piece : clock.tick()) {
				moved.add(piece);
				float beat = PlatformSequence.beat(phase, manner, clock.ticks());
				if (phase == Phase.ASSEMBLING) assertTrue(beat >= PlatformRig.worn(piece), "worn only once shut");
				else assertTrue(beat <= PlatformRig.worn(piece) && beat > PlatformRig.worn(piece) - 2.5f, "off before it opens");
			}
		}
		assertTrue(clock.isComplete());
		assertEquals(List.of(), clock.tick());
		return moved;
	}

	@Test
	void everyPieceMovesOnceInOrder() {
		for (Manner manner : Manner.values()) {
			assertEquals(List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET), run(Phase.ASSEMBLING, manner));
			assertEquals(List.of(SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS), run(Phase.DISASSEMBLING, manner));
		}
	}

	@Test
	void theFilmNeverGoesBackAndTakingOffIsTheSameBackwards() {
		for (Manner manner : Manner.values()) {
			assertEquals(0f, manner.beat(0), 1e-4f);
			assertEquals(PlatformSequence.BEATS, manner.beat(manner.ticks()), 1e-3f);
			for (float t = 0; t < manner.ticks(); t += 0.25f) {
				assertTrue(manner.beat(t + 0.25f) >= manner.beat(t));
				assertEquals(PlatformSequence.beat(Phase.ASSEMBLING, manner, manner.ticks() - t), PlatformSequence.beat(Phase.DISASSEMBLING, manner, t), 1e-4f);
			}
		}
	}

	@Test
	void stopsAndRestores() {
		PlatformSequence clock = new PlatformSequence();
		clock.restore(Phase.ASSEMBLING, Manner.ROUGH, 9999);
		assertEquals(Manner.ROUGH.ticks(), clock.ticks());
		assertFalse(clock.start(Phase.DISASSEMBLING, Manner.FINE));
		clock.stop();
		assertEquals(List.of(), clock.tick());
		assertFalse(clock.start(Phase.IDLE, Manner.FINE));
	}
}
