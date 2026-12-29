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
		clock.restore(Phase.ASSEMBLING, Manner.ROUGH, 9999, 0f);
		assertEquals(Manner.ROUGH.ticks(), clock.ticks());
		assertFalse(clock.start(Phase.DISASSEMBLING, Manner.FINE));
		clock.stop();
		assertEquals(List.of(), clock.tick());
		assertFalse(clock.start(Phase.IDLE, Manner.FINE));
		assertFalse(clock.start(Phase.RETREATING, Manner.FINE));
	}

	/** Given up at any moment, all goes back in one go, moves nothing, and the same clock is found again after a restart. */
	@Test
	void givesUp() {
		for (Phase phase : new Phase[]{Phase.ASSEMBLING, Phase.DISASSEMBLING}) for (Manner manner : Manner.values()) for (int at = 0; at <= manner.ticks(); at++) {
			PlatformSequence clock = new PlatformSequence();
			clock.giveUp();
			assertFalse(clock.isRunning());
			clock.start(phase, manner);
			for (int i = 0; i < at; i++) clock.tick();
			float left = clock.beat(0f), rest = left >= PlatformRig.DONE ? PlatformSequence.BEATS : 0f;
			clock.giveUp();
			assertEquals(left, clock.beat(0f), 1e-3f);
			assertFalse(clock.holdsWearer());
			assertFalse(clock.start(phase, manner), "not before all is back");
			int ticks = 0;
			for (float before = Math.abs(rest - left); !clock.isComplete(); ticks++) {
				assertEquals(List.of(), clock.tick());
				float now = Math.abs(rest - clock.beat(0f));
				assertTrue(now < before);
				before = now;
				PlatformSequence saved = new PlatformSequence();
				saved.restore(clock.phase(), clock.manner(), clock.ticks(), clock.from());
				assertEquals(clock.beat(0.5f), saved.beat(0.5f), 1e-4f);
				assertEquals(clock.isComplete(), saved.isComplete());
			}
			assertEquals(rest, clock.beat(0f), 1e-3f);
			assertTrue(ticks <= 40);
		}
	}

	@Test
	void holdsItsWearerForAsLongAsSomethingCanStillChangeHands() {
		for (Phase phase : new Phase[]{Phase.ASSEMBLING, Phase.DISASSEMBLING}) for (Manner manner : Manner.values()) {
			PlatformSequence clock = new PlatformSequence();
			assertFalse(clock.holdsWearer());
			clock.start(phase, manner);
			int moved = 0;
			boolean held = true;
			while (!clock.isComplete()) {
				boolean before = clock.holdsWearer();
				assertTrue(held || !before, "once only");
				held = before;
				int now = clock.tick().size();
				if (now > 0) assertTrue(before);
				moved += now;
			}
			assertEquals(4, moved);
			assertFalse(clock.holdsWearer());
		}
	}
}
