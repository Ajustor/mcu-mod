package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class LineCellsTest {

	@Test
	void eachIndexIsOneBlock() {
		for (int i = 0; i < LineCells.COUNT; i++) assertEquals(i, LineCells.index(LineCells.x(i), LineCells.y(i), LineCells.z(i)));
		for (int turn = 0; turn < 4; turn++) {
			Set<List<Integer>> places = new HashSet<>();
			for (int i = 0; i < LineCells.COUNT; i++) places.add(List.of(LineCells.alongX(i, turn), LineCells.y(i), LineCells.alongZ(i, turn)));
			assertEquals(LineCells.COUNT, places.size());
			assertTrue(places.contains(List.of(0, 0, 0)));
			assertEquals(0, Math.abs(LineCells.alongX(LineCells.HEART, turn)) + Math.abs(LineCells.alongZ(LineCells.HEART, turn)));
		}
		// Unturned, its front is to the north and its press to the east.
		assertEquals(-1, LineCells.alongZ(LineCells.index(0, 0, 0), 0));
		assertEquals(2, LineCells.alongX(LineCells.index(2, 0, 1), 0));
		// A quarter more and the front is to the east.
		assertEquals(1, LineCells.alongX(LineCells.index(0, 0, 0), 1));
	}

	/** Whatever way it is turned, a point of the rig is in the same solid. */
	@Test
	void shapesTurnWithIt() {
		for (int turn = 0; turn < 4; turn++) {
			assertTrue(isSolid(new Vector3f(1f, 0.5f, 0f), turn), "the belt");
			assertTrue(isSolid(new Vector3f(LineRig.PRESS, 1.5f, 0.8f), turn), "the press");
			assertTrue(isSolid(new Vector3f(LineRig.STAND, 1f, 0.9f), turn), "the wall of the stand");
			assertFalse(isSolid(new Vector3f(LineRig.STAND, 1f, 0f), turn), "nothing on the stand");
			assertFalse(isSolid(new Vector3f(0f, 1.5f, 0f), turn), "nothing over the belt");
		}
		for (int i = 0; i < LineCells.COUNT; i++) for (float[] box : LineCells.shape(i, 1, true)) for (int axis = 0; axis < 3; axis++) {
			assertTrue(box[axis] >= 0 && box[axis + 3] <= 16 && box[axis] < box[axis + 3]);
		}
	}

	private static boolean isSolid(Vector3f rig, int turn) {
		// From the middle of the bottom of the heart, half a block behind the middle of the machine.
		Vector3f at = new Vector3f(rig).sub(0, 0, 0.5f).rotateY(-turn * (float) Math.PI / 2f).add(0.5f, 0f, 0.5f);
		int x = (int) Math.floor(at.x), y = (int) Math.floor(at.y), z = (int) Math.floor(at.z);
		for (int i = 0; i < LineCells.COUNT; i++) {
			if (LineCells.alongX(i, turn) != x || LineCells.y(i) != y || LineCells.alongZ(i, turn) != z) continue;
			float[] in = {16 * (at.x - x), 16 * (at.y - y), 16 * (at.z - z)};
			for (float[] box : LineCells.shape(i, turn, false)) if (in[0] >= box[0] && in[0] <= box[3] && in[1] >= box[1] && in[1] <= box[4] && in[2] >= box[2] && in[2] <= box[5]) return true;
			return false;
		}
		return fail("outside");
	}
}
