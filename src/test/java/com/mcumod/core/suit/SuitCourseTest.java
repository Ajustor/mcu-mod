package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.SuitCourse.Air;
import com.mcumod.core.suit.SuitCourse.Body;
import com.mcumod.core.suit.SuitCourse.Way;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SuitCourseTest {

	private static final Vec3 HERE = new Vec3(0.5, 1, 0.5), THERE = new Vec3(20.5, 1, 0.5);

	/** Ground below 1, and a wall across the way, as wide as the world but for what is asked. */
	private static Air wall(Air hole) {
		return (x, y, z) -> y >= 1 && (x < 9 || x > 10 || hole.isFree(x, y, z));
	}

	/** Never through anything, and it gets where it says. */
	private static void walk(Air air, Body body, Vec3 from, Way way) {
		for (Vec3 point : way.points()) {
			assertTrue(SuitCourse.isClear(air, body, from, point), from + " to " + point);
			from = point;
		}
	}

	@Test
	void straightWhenItCan() {
		Way way = SuitCourse.find((x, y, z) -> y >= 1, Body.WHOLE, HERE, THERE, 4000);
		assertTrue(way.isStraight());
		assertEquals(THERE, way.points().getFirst());
	}

	@Test
	void overAWall() {
		Air air = wall((x, y, z) -> y > 6);
		Way way = SuitCourse.find(air, Body.WHOLE, HERE, THERE, 4000);
		assertTrue(way.there());
		assertFalse(way.isStraight());
		walk(air, Body.WHOLE, HERE, way);
		assertTrue(way.length(HERE) < 27, "a detour of " + way.length(HERE));
		assertTrue(way.points().size() < 7, way.points().size() + " points");
	}

	@Test
	void throughADoorButNotThroughAWindow() {
		Air door = wall((x, y, z) -> z == 3 && y < 3), window = wall((x, y, z) -> z == 3 && y == 2);
		Way way = SuitCourse.find(door, Body.WHOLE, HERE, THERE, 9000);
		assertTrue(way.there());
		walk(door, Body.WHOLE, HERE, way);
		assertFalse(SuitCourse.find(window, Body.WHOLE, HERE, THERE, 3000).there());
		way = SuitCourse.find(window, Body.PART, HERE, THERE, 9000);
		assertTrue(way.there());
		walk(window, Body.PART, HERE, way);
	}

	@Test
	void asNearAsItGets() {
		Air air = wall((x, y, z) -> false);
		Way way = SuitCourse.find(air, Body.WHOLE, HERE, THERE, 2000);
		assertFalse(way.there());
		assertEquals(8.5, way.points().getLast().x, 0.01);
		walk(air, Body.WHOLE, HERE, way);
		// Shut in on all sides, it stays where it is.
		assertTrue(SuitCourse.find((x, y, z) -> x == 0 && z == 0 && y >= 1 && y < 3, Body.WHOLE, HERE, THERE, 2000).points().isEmpty());
	}

	@Test
	void aCornerIsNotBrushed() {
		Air air = (x, y, z) -> y >= 1 && y < 3 && (z == 0 && x >= 0 && x <= 5 || x == 5 && z >= 0 && z <= 5);
		Way way = SuitCourse.find(air, Body.WHOLE, HERE, new Vec3(5.5, 1, 5.5), 2000);
		assertTrue(way.there());
		walk(air, Body.WHOLE, HERE, way);
	}

	/** A house with its only window on the far side, and one without any. */
	@Test
	void intoAHouse() {
		for (boolean window : new boolean[]{true, false}) {
			int[] looked = {0};
			Air house = (x, y, z) -> {
				looked[0]++;
				boolean inside = x > 55 && x < 69 && y < 6 && z > -52 && z < -40, wall = x >= 55 && x <= 69 && y <= 6 && z >= -52 && z <= -40 && !inside;
				return y >= 0 && (!wall || window && x == 69 && y > 0 && y < 4 && (z == -47 || z == -46));
			};
			Vec3 from = new Vec3(62.5, 2.2, -32.5), to = new Vec3(58.5, 2.2, -48.5);
			Way way = SuitCourse.find(house, Body.WHOLE, from, to, 4000);
			assertEquals(window, way.there());
			assertTrue(looked[0] < 60_000, looked[0] + " blocks");
			Vec3 at = from;
			for (Vec3 next : way.points()) {
				assertTrue(SuitCourse.isClear(house, Body.WHOLE, at, next), at + " to " + next);
				at = next;
			}
			if (window) assertEquals(to, at);
		}
	}
}
