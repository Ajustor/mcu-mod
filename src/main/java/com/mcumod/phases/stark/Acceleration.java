package com.mcumod.phases.stark;

/** How far a particle accelerator is with a new element, and what its beam looks like by then. No Minecraft in here. */
public final class Acceleration {

	/** The beam bends to the middle from there on. */
	public static final float STRIKES = 0.75f;
	/** From a quarter to the next, the light it gives is brighter; 0 is none. */
	public static final int STAGES = 4;

	private long done;

	/** A tick of work with what is there; returns what it used. */
	public long tick(long stored) {
		long used = Math.clamp(stored, 0, Math.min(StarkPower.ACCELERATOR_RATE, StarkPower.ACCELERATOR_TOTAL - done));
		done += used;
		return used;
	}

	public boolean isStarted() {
		return done > 0;
	}

	public boolean isDone() {
		return done >= StarkPower.ACCELERATOR_TOTAL;
	}

	/** 0 to 1. */
	public float part() {
		return done / (float) StarkPower.ACCELERATOR_TOTAL;
	}

	/** Never a hundred before the end. */
	public int percent() {
		return (int) (done * 100 / StarkPower.ACCELERATOR_TOTAL);
	}

	/** 1 to {@link #STAGES}. */
	public int stage() {
		return Math.min(STAGES, 1 + (int) (done * STAGES / StarkPower.ACCELERATOR_TOTAL));
	}

	public long done() {
		return done;
	}

	void set(long done) {
		this.done = Math.clamp(done, 0, StarkPower.ACCELERATOR_TOTAL);
	}

	/** What the beam turns in a tick, in radians: a lap in three seconds at first, five laps a second in the end. */
	public static float speed(float part) {
		return 0.1f + 1.47f * part * part;
	}

	/** How strong the second beam is, 0 to 1. */
	public static float strike(float part) {
		return Math.clamp((part - STRIKES) / (1 - STRIKES) * 4, 0f, 1f);
	}
}
