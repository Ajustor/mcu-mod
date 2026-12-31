package com.mcumod.phases.contract;

/** Something that takes a while, and somebody who has to stay with it. What was done is undone as slowly once they leave it. No game class in here. */
public final class Hold {

	private final int needed;
	private int done;

	/** @param needed ticks */
	public Hold(int needed) {
		this.needed = needed;
	}

	/** Somebody sets about it: from then on it is enough to stay. */
	public void begin() {
		if (done == 0) done = 1;
	}

	/** One tick. @param stays whether somebody is with it @return whether that was the last it took */
	public boolean tick(boolean stays) {
		if (done == 0 || isDone()) return false;
		done += stays ? 1 : -1;
		return isDone();
	}

	/** Whether somebody is at it, or was a moment ago. */
	public boolean isOn() {
		return done > 0 && !isDone();
	}

	public boolean isDone() {
		return done >= needed;
	}

	public int seconds() {
		return done / 20;
	}

	public int total() {
		return needed / 20;
	}

	public int done() {
		return done;
	}

	void resume(int done) {
		this.done = done;
	}
}
