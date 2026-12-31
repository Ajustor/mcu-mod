package com.mcumod.core.suit;

import java.util.ArrayList;
import java.util.List;

/**
 * The clock of the ring: how far somebody has walked. It stops when they do, and never goes back: whoever turns round leaves with what is on
 * them. No Minecraft types, unit-tested.
 */
public final class RingWalk {

	public enum Way {
		IDLE,
		/** The suit is put on, or comes off: the same film backwards. */
		ON, OFF
	}

	/** Blocks of the walkway. */
	public static final int WIDTH = 3, LENGTH = 9, CELLS = WIDTH * LENGTH;
	/** Blocks walked once all is over. */
	public static final float DONE = 8.2f;
	/** How near an end one has to come in, or one is only crossing. */
	private static final float ENTRANCE = 1.7f;

	private Way way = Way.IDLE;
	private int towards = 1;
	private float walked;

	public Way way() {
		return way;
	}

	/** 1 for whoever came in at the entrance, -1 at the other end. */
	public int towards() {
		return towards;
	}

	/** Blocks, at most so far. */
	public float walked() {
		return walked;
	}

	/** Which way one goes who is there, 0 if they are not at an end. @param along from the middle, negative at the entrance */
	public static int enters(float along) {
		return Math.abs(along) < LENGTH / 2f - ENTRANCE ? 0 : along < 0 ? 1 : -1;
	}

	public void start(Way way, int towards) {
		this.way = way;
		this.towards = towards;
		walked = 0;
	}

	public void stop() {
		way = Way.IDLE;
		walked = 0;
	}

	/** As it was sent; what has been seen here already is not taken back. */
	public void restore(Way way, int towards, float walked) {
		this.walked = way == this.way && towards == this.towards ? Math.max(this.walked, walked) : walked;
		this.way = way;
		this.towards = towards;
	}

	/** @param along where they are @return the pieces to move now, in that order; each comes once */
	public List<SuitPiece> walk(float along) {
		if (way == Way.IDLE) return List.of();
		float before = walked;
		walked = Math.max(walked, Math.min(LENGTH, LENGTH / 2f + towards * along));
		List<SuitPiece> moved = new ArrayList<>();
		for (SuitPiece piece : SuitPiece.values()) {
			float at = way == Way.ON ? RingRig.worn(piece) : LENGTH - RingRig.worn(piece);
			if (before < at && walked >= at) moved.add(piece);
		}
		return way == Way.ON ? moved : moved.reversed();
	}

	public boolean isDone() {
		return way != Way.IDLE && walked >= DONE;
	}

	/** Where in the film of a suit that is put on. */
	public float beat() {
		return beat(way, walked);
	}

	public static float beat(Way way, float walked) {
		return switch (way) {
			case IDLE -> 0;
			case ON -> walked;
			case OFF -> LENGTH - walked;
		};
	}
}
