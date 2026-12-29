package com.mcumod.core.suit;

import java.util.ArrayList;
import java.util.List;

/**
 * Clock of the suit-up platform (no Minecraft types, unit-tested). Like that of the gantry it never copies a piece: each one is moved once,
 * when its last plate has shut, or before its first one opens when it is taken off. {@link PlatformRig} says what is seen at a beat; a manner
 * only says how many ticks the beats take, so the server and every client agree on both.
 */
public final class PlatformSequence {

	public enum Phase { IDLE, ASSEMBLING, DISASSEMBLING }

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

	private Phase phase = Phase.IDLE;
	private Manner manner = Manner.FINE;
	private int ticks;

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
		return manner.ticks();
	}

	public boolean isRunning() {
		return phase != Phase.IDLE;
	}

	public boolean isComplete() {
		return isRunning() && ticks >= totalTicks();
	}

	public boolean start(Phase target, Manner manner) {
		if (isRunning() || target == Phase.IDLE) return false;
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

	/** As it was saved or sent. */
	public void restore(Phase phase, Manner manner, int ticks) {
		this.phase = phase;
		this.manner = manner;
		this.ticks = phase == Phase.IDLE ? 0 : Math.max(0, Math.min(ticks, totalTicks()));
	}

	/** Where in the film it is then: taking off is the same one backwards. */
	public static float beat(Phase phase, Manner manner, float time) {
		return switch (phase) {
			case IDLE -> 0f;
			case ASSEMBLING -> manner.beat(time);
			case DISASSEMBLING -> manner.beat(manner.ticks() - time);
		};
	}
}
