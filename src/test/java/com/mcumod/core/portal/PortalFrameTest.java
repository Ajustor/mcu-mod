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

	@Test
	void onlyTheFrontOfTheDiscIsAnEntrance() {
		assertTrue(in.crossed(new Vec3(0, 1, 0.5), new Vec3(0, 1, -0.2)));
		assertTrue(in.crossed(new Vec3(0, 1, 30), new Vec3(0, 1, -30)), "fast projectile");
		assertFalse(in.crossed(new Vec3(0, 1, -0.5), new Vec3(0, 1, 0.2)), "from behind");
		assertFalse(in.crossed(new Vec3(3, 1, 0.5), new Vec3(3, 1, -0.2)), "beside the disc");
	}
}
