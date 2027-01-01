package com.mcumod.assistant.mind;

/**
 * The one thing a language model would like to do, until the player says yes or no. A model is wrong often enough that nothing it thinks of
 * happens by itself. No Minecraft here.
 */
public final class Pending<T> {

	/** Ticks. */
	public static final int PATIENCE = 15 * 20;

	private T what;
	private Object where;
	private int left;

	/** Takes the place of what was offered before. @param where the world it is about: in another one it is off */
	public void offer(T what, Object where) {
		this.what = what;
		this.where = where;
		left = PATIENCE;
	}

	public boolean isWaiting() {
		return what != null;
	}

	/** Only once; null if nothing is offered any more. */
	public T take() {
		T taken = what;
		drop();
		return taken;
	}

	public void drop() {
		what = null;
		where = null;
		left = 0;
	}

	/** @param passes false as long as it is still being said: the time to answer starts after that */
	public void tick(Object where, boolean passes) {
		if (what == null) return;
		if (!this.where.equals(where) || passes && --left <= 0) drop();
	}
}
