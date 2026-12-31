package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlanetTest {

	/** From one to any other a ship jumps: {@code Space.NEAREST_JUMP}, and the way it still has to fly after the jump. */
	@Test
	void furtherFromEachOtherThanAJump() {
		for (Planet one : Planet.values()) for (Planet other : Planet.values()) {
			if (one == other) continue;
			double away = one.from(other.x, other.y, other.z).length();
			assertTrue(away > 1100 + 560, one + " is " + away + " from " + other);
		}
	}

	/** From one, no two of the others are behind each other: one could not aim at the second. */
	@Test
	void noneHidesAnother() {
		for (Planet from : Planet.values()) for (Planet one : Planet.values()) for (Planet other : Planet.values()) {
			if (from == one || from == other || one.ordinal() >= other.ordinal()) continue;
			Orbit.Point a = one.from(from.x, from.y, from.z), b = other.from(from.x, from.y, from.z);
			double angle = Math.toDegrees(Math.acos((a.x() * b.x() + a.y() * b.y() + a.z() * b.z()) / a.length() / b.length()));
			assertTrue(angle > 7, "from " + from + ", " + one + " and " + other + " are " + angle + " degrees apart");
		}
	}
}
