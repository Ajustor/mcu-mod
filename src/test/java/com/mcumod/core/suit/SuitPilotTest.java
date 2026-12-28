package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SuitPilotTest {

	/** Flies the whole way, and looks at every tick of it. @return ticks it took */
	private static int fly(Vec3 at, Vec3 speed, List<Vec3> points, double top) {
		List<Vec3> way = new ArrayList<>(points);
		Vec3 end = way.getLast();
		for (int tick = 0; tick < 400; tick++) {
			SuitPilot.pass(at, speed, way);
			Vec3 next = SuitPilot.steer(at, speed, way, top);
			assertTrue(next.subtract(speed).length() <= SuitPilot.PULL + 1.0E-9, "pulled by " + next.subtract(speed).length() + " at " + tick);
			assertTrue(next.length() <= Math.max(top, speed.length()) + 1.0E-9, "too fast at " + tick);
			speed = next;
			at = at.add(speed);
			if (way.size() == 1) assertTrue(at.distanceTo(end) < 60, "lost at " + tick);
			if (at.distanceTo(end) < 0.05 && speed.length() < 0.03) return tick;
		}
		throw new AssertionError("still " + at.distanceTo(end) + " away");
	}

	@Test
	void itGetsThereAndStops() {
		assertTrue(fly(Vec3.ZERO, Vec3.ZERO, List.of(new Vec3(30, 4, 0)), SuitPilot.CRUISE) < 100);
		assertTrue(fly(Vec3.ZERO, Vec3.ZERO, List.of(new Vec3(1, 0, 0)), SuitPilot.CRUISE) < 60);
		assertTrue(fly(Vec3.ZERO, new Vec3(0, 0, -0.8), List.of(new Vec3(12, 4, 0)), SuitPilot.CRUISE) < 120);
	}

	/** Fast through a wide bend, slow round a corner with something behind it, and always close to the way it was given. */
	@Test
	void itSlowsDownForACorner() {
		assertTrue(corner(1000) > 0.4, "round a bend at " + corner(1000));
		assertTrue(corner(0.8) < 0.4, "round a corner at " + corner(0.8));
	}

	/** @param room to the inside of the corner; @return its speed in the middle of it */
	private static double corner(double room) {
		Vec3 corner = new Vec3(15, 0, 0);
		SuitCourse.Air air = (x, y, z) -> x + 0.5 >= 15 - room || z + 0.5 <= room;
		List<Vec3> way = new ArrayList<>(SuitCourse.round(air, SuitCourse.Body.WHOLE, List.of(Vec3.ZERO, corner, new Vec3(15, 0, 15)))), points = List.copyOf(way);
		double middle = 0;
		Vec3 at = Vec3.ZERO, speed = Vec3.ZERO;
		double fastest = 0, near = 99, past = 0;
		for (int tick = 0; tick < 200; tick++) {
			SuitPilot.pass(at, speed, way);
			speed = SuitPilot.steer(at, speed, way, SuitPilot.CRUISE);
			at = at.add(speed);
			fastest = Math.max(fastest, speed.length());
			if (at.distanceTo(corner) < near) {
				near = at.distanceTo(corner);
				middle = speed.length();
			}
			Vec3 here = at;
			past = Math.max(past, points.stream().mapToDouble(p -> p.distanceTo(here)).min().orElse(99));
		}
		assertTrue(fastest > 0.7, "as fast as " + fastest);
		assertTrue(past < 0.75, "it leaves its way by " + past);
		return middle;
	}

	@Test
	void itTouchesTheGroundSlowly() {
		Vec3 at = new Vec3(0.8, 12, -0.5), speed = new Vec3(0.2, 0, 0), spot = Vec3.ZERO;
		int tick = 0;
		for (; at.y > 0 && tick < 200; tick++) {
			speed = SuitPilot.land(at, speed, spot);
			at = at.add(speed);
		}
		assertTrue(tick < 90, tick + " ticks");
		assertTrue(-speed.y < 0.12, "it hits it at " + -speed.y);
		assertEquals(0, at.horizontalDistance(), 0.1);
	}

	@Test
	void headings() {
		assertEquals(90, SuitPilot.turn(0, 90, 1, 180));
		assertEquals(190, SuitPilot.turn(170, -170, 1, 180), 0.001);
		assertEquals(180, SuitPilot.turn(170, -90, 1, 10), 0.001);
		assertEquals(-90, SuitPilot.heading(new Vec3(1, 0, 0)), 0.001);
	}
}
