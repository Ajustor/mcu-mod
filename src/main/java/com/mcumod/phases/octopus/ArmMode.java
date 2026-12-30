package com.mcumod.phases.octopus;

/** What an arm does. No Minecraft types. */
public enum ArmMode {

	/** Whatever its wearer does: arched when they stand, trailing when they walk or fall, close to them when they crouch. */
	REST(false),
	/** As if they walked, or crouched, whatever they do. */
	WALK(false), FOLD(false),
	/** The claw planted on a wall or a ceiling, for as long as it is told. */
	HOLD(true),
	/** It goes to something and closes on it. */
	REACH(true),
	/** Drawn back, thrown at something, and back to its rest on its own. */
	STRIKE(true),
	/** Planted on the ground, under a wearer it carries. */
	CARRY(true),
	/** Held in front of the chest, across the one of the other side: nothing gets through. */
	CROSS(false);

	/** It needs a place. */
	public final boolean aims;

	ArmMode(boolean aims) {
		this.aims = aims;
	}

	/** The claw is planted: the place does not move, and neither does the claw. */
	public boolean isPlanted() {
		return this == HOLD || this == CARRY;
	}
}
