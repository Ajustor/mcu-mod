package com.mcumod.client.anim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where the arm points, worked out again the way the model turns its limbs. The body faces +z, its right is -x. */
class PulledFlightTest {

	private static Vec3 points(int side, Vec3 moves, float lean) {
		float[] arm = {0.12f, 0f, 0.16f * side};
		PulledFlight.stretch(side, arm, moves.x, moves.y, moves.z, lean, 1f);
		// Down the arm, in a model whose y goes down and whose front is -z: x, then y, then z.
		double x = 0, y = Math.cos(arm[0]), z = Math.sin(arm[0]);
		double x1 = z * Math.sin(arm[1]), z1 = z * Math.cos(arm[1]);
		double x2 = x1 * Math.cos(arm[2]) - y * Math.sin(arm[2]), y2 = x1 * Math.sin(arm[2]) + y * Math.cos(arm[2]);
		// Into the world: up is up, the front is +z; then the body leans forward.
		double up = -y2, front = -z1, l = Math.toRadians(lean);
		return new Vec3(x2, up * Math.cos(l) - front * Math.sin(l), up * Math.sin(l) + front * Math.cos(l));
	}

	private static void ahead(Vec3 moves, float lean) {
		for (int side : new int[]{1, -1}) {
			double same = points(side, moves, lean).dot(moves.normalize());
			assertTrue(same > 0.97, side + " " + moves + " leaning " + lean + ": " + points(side, moves, lean));
		}
	}

	@Test
	void theArmPointsTheWayOneGoes() {
		ahead(new Vec3(0, 0, 0.54), 0);
		ahead(new Vec3(0, 0, 0.54), 51);
		ahead(new Vec3(0, 0, 1.08), 90);
		ahead(new Vec3(0, 0.37, 0), 0);
		ahead(new Vec3(0, -0.37, 0), 0);
		ahead(new Vec3(0, 0.7, 0.7), 45);
		ahead(new Vec3(0, -0.7, 0.7), 135);
	}

	@Test
	void toItsOwnSideAndLessAcross() {
		assertTrue(points(1, new Vec3(-0.5, 0, 0), 0).x < -0.8);
		assertTrue(points(-1, new Vec3(0.5, 0, 0), 0).x > 0.8);
		double across = points(1, new Vec3(0.5, 0, 0), 0).x;
		assertTrue(across > 0.3 && across < 0.7, "across: " + across);
	}

	@Test
	void bothArmsMirrorEachOther() {
		Vec3 right = points(1, new Vec3(-0.2, 0.1, 0.5), 40), left = points(-1, new Vec3(0.2, 0.1, 0.5), 40);
		assertEquals(right.x, -left.x, 1.0E-5);
		assertEquals(right.y, left.y, 1.0E-5);
		assertEquals(right.z, left.z, 1.0E-5);
	}

	@Test
	void pullsWithThePaceAndNeverBackwards() {
		assertEquals(0f, PulledFlight.pull(Vec3.ZERO));
		assertEquals(1f, PulledFlight.pull(new Vec3(0, 0, 0.54)), 1.0E-5);
		assertEquals(0f, PulledFlight.pull(new Vec3(0, 0, -0.54)), 1.0E-5);
		assertTrue(PulledFlight.pull(new Vec3(0, 0, 0.1)) < 0.4f);
	}
}
