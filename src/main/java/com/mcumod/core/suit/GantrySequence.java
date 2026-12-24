package com.mcumod.core.suit;

/**
 * Pure state machine of the armor gantry (no Minecraft types, unit-tested).
 *
 * <p>Anti-duplication rule: a piece is never copied. During assembly, each step MOVES exactly one piece from the
 * gantry rack to the wearer at the moment {@link Step#TRANSFER} is returned; during disassembly, the reverse, but
 * before the arms take the piece apart rather than after they have put it together.
 * Interrupting the sequence at any point therefore leaves every piece in exactly one place.
 */
public final class GantrySequence {

	public enum Phase { IDLE, ASSEMBLING, DISASSEMBLING }

	/** What the owner must do after a tick. */
	public enum Step { NONE, TRANSFER }

	/** Ticks spent on each piece: arms move in, piece clamps, sparks, lock. */
	public static final int TICKS_PER_PIECE = 36;
	/** Small lead-in before the first piece (arms unfold, sound). */
	public static final int LEAD_IN_TICKS = 16;

	private Phase phase = Phase.IDLE;
	private int ticks;

	public Phase phase() {
		return phase;
	}

	public int ticks() {
		return ticks;
	}

	public boolean isRunning() {
		return phase != Phase.IDLE;
	}

	public int totalTicks() {
		return LEAD_IN_TICKS + TICKS_PER_PIECE * SuitPiece.values().length;
	}

	/** 0..1 progress, for rendering. */
	public float progress() {
		return phase == Phase.IDLE ? 0f : Math.min(1f, ticks / (float) totalTicks());
	}

	/** Piece currently being handled (assembly order, or reverse for disassembly). */
	public SuitPiece currentPiece() {
		int index = Math.max(0, ticks - LEAD_IN_TICKS - 1) / TICKS_PER_PIECE;
		index = Math.min(index, SuitPiece.values().length - 1);
		return phase == Phase.DISASSEMBLING ? SuitPiece.byOrdinal(SuitPiece.values().length - 1 - index) : SuitPiece.byOrdinal(index);
	}

	public boolean start(Phase target) {
		if (phase != Phase.IDLE || target == Phase.IDLE) return false;
		phase = target;
		ticks = 0;
		return true;
	}

	/**
	 * Advances one tick. Returns {@link Step#TRANSFER} on the tick where {@link #currentPiece()} must be moved
	 * (end of its slot, once the arms have "locked" it; start of its slot when taken off). After handling it, the owner checks
	 * {@link #isComplete()} and calls {@link #stop()}.
	 */
	public Step tick() {
		if (phase == Phase.IDLE || ticks >= totalTicks()) return Step.NONE;
		ticks++;
		int at = phase == Phase.ASSEMBLING ? 0 : 1;
		return ticks > LEAD_IN_TICKS && (ticks - LEAD_IN_TICKS) % TICKS_PER_PIECE == at ? Step.TRANSFER : Step.NONE;
	}

	public boolean isComplete() {
		return phase != Phase.IDLE && ticks >= totalTicks();
	}

	/** Ends or aborts the sequence. Safe at any time thanks to the move-only rule. */
	public void stop() {
		phase = Phase.IDLE;
		ticks = 0;
	}

	/** Restores a saved/synced state (block entity load, client sync). */
	public void restore(Phase phase, int ticks) {
		this.phase = phase;
		this.ticks = phase == Phase.IDLE ? 0 : Math.max(0, Math.min(ticks, totalTicks()));
	}
}
