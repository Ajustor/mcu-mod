package com.mcumod.phases.combo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class ShoulderRideTest {

	@Test
	void onTheLeftOfWhoeverStands() {
		assertNear(new Vec3(0.4, 1.3, 0), ShoulderRide.turned(0.4, 1.3, 0, 0, 0)); // looks south: his left is the east
		assertNear(new Vec3(0, 1.3, 0.4), ShoulderRide.turned(0.4, 1.3, 90, 0, 0)); // west: the south
		assertNear(new Vec3(-0.4, 1.3, 0), ShoulderRide.turned(0.4, 1.3, 180, 0, 0));
	}

	@Test
	void aheadOfTheHipsOnceLyingInTheAir() {
		Vec3 flat = ShoulderRide.turned(0.4, 1.3, 0, 90, 0);
		assertNear(new Vec3(0.4, 0.9, 0.4), flat);
	}

	/** The same turns, in the same order, as those the body is drawn with. */
	@Test
	void whereTheShoulderIsDrawn() {
		for (int yaw = -180; yaw < 180; yaw += 35) for (int lean = -20; lean <= 150; lean += 17) for (int roll = -50; roll <= 50; roll += 20) {
			float d = (float) Math.PI / 180;
			// Seen from the front of the model, its left arm is on the side of the negative x once it has been turned.
			Vector3f drawn = new Matrix4f().rotateY((180 - yaw) * d).translate(0, 0.9f, 0).rotateZ(-roll * d).rotateX(-lean * d).translate(0, -0.9f, 0).transformPosition(new Vector3f(-0.4f, 1.3f, 0));
			assertNear(new Vec3(drawn.x, drawn.y, drawn.z), ShoulderRide.turned(0.4, 1.3, yaw, lean, roll));
		}
	}

	private static void assertNear(Vec3 expected, Vec3 is) {
		assertTrue(expected.distanceTo(is) < 1.0e-4, expected + " but " + is);
	}

	@Test
	void theHigherTheHarderUpToAPoint() {
		assertEquals(0, Passenger.force(2.5), 1e-9);
		assertEquals(0.5, Passenger.force(10.25), 1e-9);
		assertEquals(1, Passenger.force(60), 1e-9);
	}
}
