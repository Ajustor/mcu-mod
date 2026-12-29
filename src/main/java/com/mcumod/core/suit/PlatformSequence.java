package com.mcumod.core.suit;

import java.util.ArrayList;
import java.util.List;

/**
 * Clock of the suit-up platform (no Minecraft types, unit-tested). Like that of the gantry it never copies a piece: each one is moved once,
 * when its last plate has shut, or before its first one opens when it is taken off. {@link PlatformRig} says what is seen at a beat; a manner
 * only says how many ticks the beats take, so the server and every client agree on both.
 */
public final class PlatformSequence {

	public enum Phase {
		IDLE, ASSEMBLING, DISASSEMBLING,
		/** Given up: all goes back to its place at once, and nothing changes hands any more. */
		RETREATING
	}

	/** How a suit is put on. */
	public enum Manner {
		/** Smooth and quick. */
		FINE(160, 0f),
		/** Half as long again, by fits and starts, as chains pull. */
		ROUGH(240, 1f);

		/** Ticks between two pulls of a chain: the length is a multiple of it. */
		private static final float PULL = 12f;
		private final int ticks;
		private final float jolt;

		Manner(int ticks, float jolt) {
			this.ticks = ticks;
			this.jolt = jolt;
		}

		public int ticks() {
			return ticks;
		}

		/** Where in the film that is, 0 to {@link #BEATS}; it never goes back. */
		public float beat(float time) {
			float t = Math.max(0f, Math.min(ticks, time));
			return t * BEATS / ticks - jolt * (float) Math.sin(2 * Math.PI * t / PULL);
		}
	}

	/** Length of the film. */
	public static final float BEATS = 160f;
	/** Beats a tick, when all goes back. */
	private static final float RETREAT = 4f;

	private Phase phase = Phase.IDLE;
	private Manner manner = Manner.FINE;
	private int ticks;
	/** The beat it was given up at. */
	private float from;

	public Phase phase() {
		return phase;
	}

	public Manner manner() {
		return manner;
	}

	public int ticks() {
		return ticks;
	}

	public int totalTicks() {
		return phase == Phase.RETREATING ? (int) Math.ceil(Math.abs(end() - from) / RETREAT) : manner.ticks();
	}

	public float from() {
		return from;
	}

	/** Once the mask is shut there is nothing left to take back: the film just ends, sooner. */
	private float end() {
		return from >= PlatformRig.DONE ? BEATS : 0f;
	}

	public boolean isRunning() {
		return phase != Phase.IDLE;
	}

	/** Whether there is still somebody between the arms. */
	public boolean holdsWearer() {
		return switch (phase) {
			case ASSEMBLING -> beat(0f) < PlatformRig.DONE;
			case DISASSEMBLING -> beat(0f) > PlatformRig.Load.LEGS.there;
			default -> false;
		};
	}

	public boolean isComplete() {
		return isRunning() && ticks >= totalTicks();
	}

	public boolean start(Phase target, Manner manner) {
		if (isRunning() || target != Phase.ASSEMBLING && target != Phase.DISASSEMBLING) return false;
		phase = target;
		this.manner = manner;
		ticks = 0;
		return true;
	}

	/** Goes on by one tick. @return the pieces to move now, in that order; each comes once in a whole sequence */
	public List<SuitPiece> tick() {
		if (!isRunning() || isComplete()) return List.of();
		float before = beat(phase, manner, ticks), now = beat(phase, manner, ++ticks);
		List<SuitPiece> moved = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			float shut = PlatformRig.worn(piece);
			if (phase == Phase.ASSEMBLING ? before < shut && now >= shut : before > shut && now <= shut) moved.add(piece);
		}
		return phase == Phase.ASSEMBLING ? moved : moved.reversed();
	}

	/** Safe at any time, since pieces are only ever moved. */
	public void stop() {
		phase = Phase.IDLE;
		ticks = 0;
	}

	/** Safe at any time too: what has been moved stays where it is, only the arms go back. */
	public void giveUp() {
		if (!isRunning() || phase == Phase.RETREATING) return;
		from = beat(0f);
		phase = Phase.RETREATING;
		ticks = 0;
	}

	/** As it was saved or sent. */
	public void restore(Phase phase, Manner manner, int ticks, float from) {
		this.phase = phase;
		this.manner = manner;
		this.from = Math.max(0f, Math.min(BEATS, from));
		this.ticks = phase == Phase.IDLE ? 0 : Math.max(0, Math.min(ticks, totalTicks()));
	}

	/** Where in the film it is, that far into the next tick. */
	public float beat(float partial) {
		if (phase != Phase.RETREATING) return beat(phase, manner, Math.min(ticks + partial, totalTicks()));
		float gone = RETREAT * (ticks + partial);
		return end() > from ? Math.min(BEATS, from + gone) : Math.max(0f, from - gone);
	}

	/** Where in the film it is then: taking off is the same one backwards. */
	public static float beat(Phase phase, Manner manner, float time) {
		return switch (phase) {
			case IDLE, RETREATING -> 0f;
			case ASSEMBLING -> manner.beat(time);
			case DISASSEMBLING -> manner.beat(manner.ticks() - time);
		};
	}
}
