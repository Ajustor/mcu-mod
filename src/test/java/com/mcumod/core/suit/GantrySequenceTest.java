package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GantrySequenceTest {

	private static List<SuitPiece> runToEnd(GantrySequence seq) {
		List<SuitPiece> transferred = new ArrayList<>();
		for (int i = 0; i < 10_000 && !seq.isComplete(); i++) {
			if (seq.tick() == GantrySequence.Step.TRANSFER) transferred.add(seq.currentPiece());
		}
		return transferred;
	}

	@Test
	void assemblyTransfersEachPieceOnceInOrder() {
		GantrySequence seq = new GantrySequence();
		assertTrue(seq.start(GantrySequence.Phase.ASSEMBLING));
		assertEquals(List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET), runToEnd(seq));
		assertTrue(seq.isComplete());
		assertEquals(1f, seq.progress());
	}

	@Test
	void disassemblyRunsInReverse() {
		GantrySequence seq = new GantrySequence();
		seq.start(GantrySequence.Phase.DISASSEMBLING);
		assertEquals(List.of(SuitPiece.HELMET, SuitPiece.CHEST, SuitPiece.LEGS, SuitPiece.BOOTS), runToEnd(seq));
	}

	/** Put on once the arms are done with it, taken off before they start. */
	@Test
	void aPieceIsOnTheRackWhileTheArmsHandleIt() {
		GantrySequence on = new GantrySequence(), off = new GantrySequence();
		on.start(GantrySequence.Phase.ASSEMBLING);
		off.start(GantrySequence.Phase.DISASSEMBLING);
		int first = 0, firstOff = 0;
		for (int i = 1; i <= on.totalTicks(); i++) {
			if (on.tick() == GantrySequence.Step.TRANSFER && first == 0) first = i;
			if (off.tick() == GantrySequence.Step.TRANSFER && firstOff == 0) firstOff = i;
		}
		assertEquals(GantrySequence.LEAD_IN_TICKS + GantrySequence.TICKS_PER_PIECE, first);
		assertEquals(GantrySequence.LEAD_IN_TICKS + 1, firstOff);
	}

	@Test
	void cannotStartWhileRunningAndStopResets() {
		GantrySequence seq = new GantrySequence();
		seq.start(GantrySequence.Phase.ASSEMBLING);
		assertFalse(seq.start(GantrySequence.Phase.DISASSEMBLING));
		seq.tick();
		seq.stop();
		assertEquals(GantrySequence.Phase.IDLE, seq.phase());
		assertEquals(GantrySequence.Step.NONE, seq.tick());
	}

	@Test
	void noTransferAfterCompletion() {
		GantrySequence seq = new GantrySequence();
		seq.start(GantrySequence.Phase.ASSEMBLING);
		runToEnd(seq);
		assertEquals(GantrySequence.Step.NONE, seq.tick());
	}

	@Test
	void restoreClampsTicks() {
		GantrySequence seq = new GantrySequence();
		seq.restore(GantrySequence.Phase.ASSEMBLING, 99_999);
		assertEquals(seq.totalTicks(), seq.ticks());
		seq.restore(GantrySequence.Phase.IDLE, 50);
		assertEquals(0, seq.ticks());
	}
}
