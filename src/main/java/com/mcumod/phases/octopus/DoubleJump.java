package com.mcumod.phases.octopus;

/**
 * The jump key pressed twice in a row, counted as the game does for those who fly: that is only counted by the game for whoever may, and nobody
 * who is carried by arms flies. Hopping on the spot, or holding the key, is nothing of the kind. No Minecraft types, unit-tested.
 */
public final class DoubleJump {

	/** Ticks the second press may take, the one it comes at included. */
	static final int WITHIN = 7;

	private boolean down;
	private int left;

	/** Once a tick. True on the second press. */
	public boolean tick(boolean jumps) {
		boolean pressed = jumps && !down, twice = pressed && left > 0;
		down = jumps;
		if (pressed) left = twice ? 0 : WITHIN;
		if (left > 0) left--;
		return twice;
	}
}
