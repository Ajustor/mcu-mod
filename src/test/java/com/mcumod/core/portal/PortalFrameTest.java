package com.mcumod.core.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PortalFrameTest {

	/** Opens towards +Z (yaw 0) at the origin; the exit opens towards -X (yaw 90) far away. */
	private final PortalFrame in = new PortalFrame(new Vec3(0, 1, 0), 0f, 1.3);
	private final PortalFrame out = new PortalFrame(new Vec3(100, 65, 100), 90f, 1.3);

	private static void near(Vec3 expected, Vec3 actual) {
		assertEquals(0, expected.distanceTo(actual), 1e-6, () -> expected + " != " + actual);
	}

	@Test
	void walkingInComesOutForwards() {
		near(new Vec3(-1, 0, 0), in.rotate(new Vec3(0, 0, -1), out));
		near(out.normal(), in.rotate(in.normal().scale(-1), out));
	}

	@Test
	void momentumAndHeightAreKept() {
		Vec3 v = new Vec3(0.3, -0.7, -1.2);
		assertEquals(v.length(), in.rotate(v, out).length(), 1e-9);
		assertEquals(-0.7, in.rotate(v, out).y, 1e-9);
		near(new Vec3(100, 65.5, 100), in.map(new Vec3(0, 1.5, 0), out));
	}

	@Test
	void goingThereAndBackIsNeutral() {
		Vec3 p = new Vec3(0.4, 1.8, -0.6);
		near(p, out.map(in.map(p, out), in));
	}

	/** On the ground here, overhead there. */
	private final PortalFrame floor = new PortalFrame(new Vec3(0, 1, 0), 180f, Tilt.FLOOR.pitch, 1.3);
	private final PortalFrame ceiling = new PortalFrame(new Vec3(100, 65, 100), 90f, Tilt.CEILING.pitch, 1.3);

	@Test
	void fallingInFallsOutFacingTheMark() {
		near(new Vec3(0, -1, 0), floor.rotate(new Vec3(0, -1, 0), ceiling));
		near(ceiling.normal(), floor.rotate(floor.normal().scale(-1), ceiling));
		near(floor.normal(), ceiling.rotate(ceiling.normal().scale(-1), floor));
		near(new Vec3(-1, 0, 0), floor.rotate(new Vec3(0, 0, 1), ceiling));
		Vec3 p = new Vec3(0.4, 1.8, -0.6);
		near(p, ceiling.map(floor.map(p, ceiling), floor));
	}

	@Test
	void discsSpreadAcrossTheirFront() {
		for (PortalFrame frame : new PortalFrame[]{in, out, floor, ceiling}) {
			assertEquals(0, frame.right().dot(frame.normal()), 1e-9);
			assertEquals(1, frame.up().length(), 1e-9);
			near(frame.normal(), frame.up().cross(frame.right()));
		}
		near(new Vec3(0, 1, 0), in.up());
	}

	@Test
	void flatOnesAreEnteredFromAboveOrBelow() {
		assertTrue(floor.crossed(new Vec3(0, 2, 0), new Vec3(0, 0.5, 0)));
		assertFalse(floor.crossed(new Vec3(0, 0.5, 0), new Vec3(0, 2, 0)));
		assertTrue(ceiling.crossed(new Vec3(100, 64, 100), new Vec3(100, 66, 100)));
		assertTrue(floor.touches(new Vec3(0.5, 0.92, 0)), "standing on it");
		assertFalse(floor.touches(new Vec3(1.2, 0.92, 0)), "beside it");
		assertFalse(ceiling.touches(new Vec3(100, 65, 100)));
	}

	@Test
	void oneKnowsWhoCameThrough() {
		PortalFrame here = new PortalFrame(new Vec3(0, 65, 0), 0f, 1.3), there = new PortalFrame(new Vec3(12, 65, 0), 0f, 1.3);
		assertTrue(here.leads(there, new Vec3(0, 64, 0.2), new Vec3(12, 64, 0.2), 6), "one step");
		assertTrue(here.leads(there, new Vec3(0.5, 64, 2), new Vec3(11.5, 64, 1), 6), "told a little late");
		assertFalse(here.leads(there, new Vec3(0, 64, 0.2), new Vec3(3, 64, 0.2), 6), "a leap beside it");
		assertFalse(here.leads(there, new Vec3(0, 64, 5), new Vec3(6.5, 64, 3), 6), "sent half the way");
		assertFalse(here.leads(there, new Vec3(0, 64, 20), new Vec3(12, 64, 1), 6), "sent to the other end from far away");
		assertFalse(here.leads(there, new Vec3(0, 64, 1), new Vec3(40, 64, 1), 6), "sent somewhere else");
	}

	@Test
	void onlyTheFrontOfTheDiscIsAnEntrance() {
		assertTrue(in.crossed(new Vec3(0, 1, 0.5), new Vec3(0, 1, -0.2)));
		assertTrue(in.crossed(new Vec3(0, 1, 30), new Vec3(0, 1, -30)), "fast projectile");
		assertFalse(in.crossed(new Vec3(0, 1, -0.5), new Vec3(0, 1, 0.2)), "from behind");
		assertFalse(in.crossed(new Vec3(3, 1, 0.5), new Vec3(3, 1, -0.2)), "beside the disc");
	}
}
