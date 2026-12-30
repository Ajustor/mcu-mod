package com.mcumod.core.suit;

/**
 * Clock of the production line (no Minecraft types, unit-tested): boots, legs, chest and helmet, one after the other. {@link LineRig} says what is
 * seen at a tick of a piece. It only goes on when it is told to, so without current everything stays where it is; and each piece waits, before its
 * first tick, for {@link #begin} to say that what it is made of is in the machine.
 */
public final class LineSequence {

	public enum Phase {
		IDLE, MAKING,
		/** Given up: the piece goes back to what it was made of, or if it is already on the stand the hoist only ends its way. */
		RETREATING
	}

	/** Ticks of one piece, 20 seconds. */
	public static final int TICKS = 400;
	/** Ticks of a piece in one, when all goes back. */
	private static final int RETREAT = 8;
	private static final SuitPiece[] PIECES = {SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET};

	private Phase phase = Phase.IDLE;
	private int index, ticks;
	private boolean begun;

	public Phase phase() {
		return phase;
	}

	/** The piece it is at. */
	public SuitPiece piece() {
		return PIECES[index];
	}

	/** Of that piece, 0 to {@link #TICKS}. */
	public int ticks() {
		return ticks;
	}

	public boolean begun() {
		return begun;
	}

	public boolean isRunning() {
		return phase != Phase.IDLE;
	}

	/** Whether what that piece is made of has to be taken before it goes on. */
	public boolean waits() {
		return phase == Phase.MAKING && !begun;
	}

	/** Whether the piece is on the stand for good: until then, what it is made of is still in the machine. */
	public boolean isPlaced() {
		return ticks >= LineRig.PLACED;
	}

	public boolean start() {
		if (isRunning()) return false;
		phase = Phase.MAKING;
		index = 0;
		ticks = 0;
		begun = false;
		return true;
	}

	/** What the piece is made of has been taken. */
	public void begin() {
		if (waits()) begun = true;
	}

	/** Goes on by one tick. @return the piece that is on the stand from now on, once each, or null */
	public SuitPiece tick() {
		if (phase == Phase.RETREATING) {
			ticks = isPlaced() ? Math.min(TICKS, ticks + RETREAT) : Math.max(0, ticks - RETREAT);
			if (ticks == 0 || ticks == TICKS) rest();
			return null;
		}
		if (phase == Phase.IDLE || !begun) return null;
		ticks++;
		SuitPiece placed = ticks == LineRig.PLACED ? piece() : null;
		if (ticks == TICKS) {
			if (index == PIECES.length - 1) rest();
			else {
				index++;
				ticks = 0;
				begun = false;
			}
		}
		return placed;
	}

	/** Gives up what is left to do. @return the piece whose ingredients are to be given back, or null if none was begun, or it is already done */
	public SuitPiece stop() {
		if (phase != Phase.MAKING) return null;
		SuitPiece lost = begun && !isPlaced() ? piece() : null;
		begun = false;
		if (ticks == 0) rest();
		else phase = Phase.RETREATING;
		return lost;
	}

	private void rest() {
		phase = Phase.IDLE;
		index = 0;
		ticks = 0;
		begun = false;
	}

	/** As it was saved or sent. */
	public void restore(Phase phase, SuitPiece piece, int ticks, boolean begun) {
		rest();
		if (phase == Phase.IDLE) return;
		this.phase = phase;
		for (int i = 0; i < PIECES.length; i++) if (PIECES[i] == piece) index = i;
		this.ticks = Math.max(0, Math.min(ticks, TICKS - 1));
		this.begun = phase == Phase.MAKING && (begun || this.ticks > 0);
		if (phase == Phase.RETREATING && this.ticks == 0) rest();
	}

	/** Which tick of the piece is seen that far into the next one; without current, ask for 0. */
	public float time(float partial) {
		if (phase == Phase.IDLE || waits()) return 0f;
		int way = phase == Phase.MAKING ? 1 : isPlaced() ? RETREAT : -RETREAT;
		return Math.max(0f, Math.min(TICKS, ticks + way * partial));
	}

	/** Of the whole suit, 0 to 1. */
	public float progress() {
		return phase == Phase.MAKING ? (index + ticks / (float) TICKS) / PIECES.length : 0f;
	}
}
