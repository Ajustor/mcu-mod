package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The way the pilot takes from one world to another, flown with the real rules of the ship. */
class CourseTest {

	/** Ticks it takes, or -1 when it got lost. @return and never into another world on the way */
	private static int flies(Planet from, Planet goal) {
		double x = from.x + 0.1, y = from.y + (from.hasAir() ? Orbit.RADIUS + Orbit.HEIGHT : 0), z = from.z + (from.hasAir() ? 0 : Planet.LEFT + 2);
		float yaw = 90;
		ShipFlight.Motion now = new ShipFlight.Motion(0, 1, 0);
		for (int t = 0; t < 2400; t++) {
			Course.Helm helm = Course.inSpace(goal, x, y, z);
			yaw = ShipFlight.turn(yaw, (float) helm.yaw());
			now = ShipFlight.fly(now, yaw, (float) helm.pitch(), 1, 0, false, false, true);
			Planet near = Planet.nearest(x, y, z);
			Orbit.Point at = near.from(x, y, z);
			now = near.hasAir() ? Orbit.steer(at, now) : Orbit.wait(at, now);
			x += now.x();
			y += now.y();
			z += now.z();
			if (Course.jumps(goal, x, y, z, yaw, t)) {
				double dx = x - goal.x, dz = z - goal.z, far = Math.hypot(dx, dz);
				x = goal.x + dx / far * Space.COMES_OUT;
				y = Math.clamp(y, 60, 160);
				z = goal.z + dz / far * Space.COMES_OUT;
			}
			near = Planet.nearest(x, y, z);
			at = near.from(x, y, z);
			if (near.hasAir() ? Orbit.enters(at, now) : at.length() < Planet.ENTERED) {
				assertEquals(goal, near, "from " + from + " to " + goal + " at " + t);
				return t;
			}
		}
		return -1;
	}

	@Test
	void fromEveryWorldToEveryOther() {
		for (Planet from : Planet.values()) for (Planet goal : Planet.values()) {
			if (from == goal) continue;
			int ticks = flies(from, goal);
			assertTrue(ticks > 0 && ticks < 1200, "from " + from + " to " + goal + ": " + ticks);
		}
	}

	@Test
	void itClimbsOutOfAWorldWithAir() {
		assertTrue(Course.out(Planet.TITAN, 0, 100, 0, 33).pitch() < -40);
		assertEquals(33, Course.out(Planet.TITAN, 0, 100, 0, 33).yaw(), 1e-9);
	}

	@Test
	void itGoesStraightOutOfTheOthers() {
		Course.Helm helm = Course.out(Planet.KNOWHERE, 0, 128, 60, 0);
		assertEquals(0, helm.yaw(), 1e-6); // south is where z grows
		assertEquals(0, helm.pitch(), 15);
	}

	@Test
	void itIsThereOnceOneSeesTheGround() {
		assertFalse(Course.isThere(Planet.TITAN, 600));
		assertTrue(Course.isThere(Planet.TITAN, 320));
		assertTrue(Course.isThere(Planet.KNOWHERE, 600));
	}
}
