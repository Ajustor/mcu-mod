package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.core.suit.LineSequence.Phase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LineSequenceTest {

	private static final List<SuitPiece> ORDER = List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET);

	/** That many ticks from the start, ingredients at hand. */
	private static LineSequence after(int ticks) {
		LineSequence clock = new LineSequence();
		assertTrue(clock.start());
		for (int i = 0; i < ticks; i++) {
			clock.begin();
			clock.tick();
		}
		return clock;
	}

	@Test
	void everyPieceIsMadeOnceInOrder() {
		LineSequence clock = new LineSequence();
		assertNull(clock.tick());
		assertTrue(clock.start());
		assertFalse(clock.start());
		List<SuitPiece> begun = new ArrayList<>(), placed = new ArrayList<>();
		int ticks = 0;
		float progress = 0f;
		while (clock.isRunning()) {
			if (clock.waits()) {
				assertNull(clock.tick(), "not without what it is made of");
				assertEquals(0f, clock.time(0.7f));
				begun.add(clock.piece());
				clock.begin();
			}
			assertTrue(clock.progress() >= progress);
			progress = clock.progress();
			SuitPiece piece = clock.tick();
			ticks++;
			if (piece != null) {
				placed.add(piece);
				assertEquals(LineRig.PLACED, clock.ticks());
				assertEquals(begun.getLast(), piece);
			}
		}
		assertEquals(ORDER, begun);
		assertEquals(ORDER, placed);
		assertEquals(4 * LineSequence.TICKS, ticks);
	}

	/** At any tick: either what the piece is made of comes back, or the piece is on the stand, never both and never neither. */
	@Test
	void stoppedAtAnyMomentNothingIsLostNorDoubled() {
		for (int at = 0; at < 4 * LineSequence.TICKS; at++) {
			LineSequence clock = new LineSequence();
			clock.start();
			int taken = 0, placed = 0;
			for (int i = 0; i < at; i++) {
				if (clock.waits()) {
					clock.begin();
					taken++;
				}
				if (clock.tick() != null) placed++;
			}
			float seen = clock.time(0f);
			SuitPiece back = clock.stop();
			assertEquals(taken, placed + (back == null ? 0 : 1), "at " + at);
			assertNull(clock.stop(), "once only");
			if (clock.isRunning()) {
				assertEquals(seen, clock.time(0f));
				assertFalse(clock.start(), "not before all is back");
			}
			int ticks = 0;
			for (; clock.isRunning(); ticks++) {
				assertNull(clock.tick());
				assertFalse(clock.waits());
			}
			assertTrue(ticks <= 50);
			assertTrue(clock.start());
		}
	}

	@Test
	void aSavedClockGoesOnAsIfNothingHadHappened() {
		for (int at = 0; at < 2 * LineSequence.TICKS; at += 7) for (boolean stopped : new boolean[]{false, true}) {
			LineSequence clock = after(at), saved = new LineSequence();
			if (stopped) clock.stop();
			saved.restore(clock.phase(), clock.piece(), clock.ticks(), clock.begun());
			for (int i = 0; i < 2 * LineSequence.TICKS; i++) {
				assertEquals(clock.phase(), saved.phase());
				assertEquals(clock.waits(), saved.waits());
				assertEquals(clock.time(0.5f), saved.time(0.5f));
				clock.begin();
				saved.begin();
				assertEquals(clock.tick(), saved.tick());
			}
		}
	}

	@Test
	void whatIsSeenNeverJumps() {
		LineSequence clock = after(200);
		assertEquals(200.5f, clock.time(0.5f));
		clock.stop();
		float before = clock.time(0f);
		while (clock.isRunning()) {
			assertEquals(before, clock.time(0f), 1e-4f);
			before = clock.time(1f);
			clock.tick();
		}
		clock = after(LineRig.PLACED + 3);
		assertNull(clock.stop());
		assertTrue(clock.time(1f) > clock.time(0f), "the hoist only ends its way");
		clock.restore(Phase.MAKING, SuitPiece.CHEST, 9999, true);
		assertEquals(LineSequence.TICKS - 1, clock.ticks());
	}
}
