package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PlatformCellsTest {

	@Test
	void everyCellIsCountedOnce() {
		Set<Integer> seen = new HashSet<>();
		for (int i = 0; i < PlatformCells.COUNT; i++) {
			assertEquals(i, PlatformCells.index(PlatformCells.x(i), PlatformCells.z(i)));
			assertTrue(Math.abs(PlatformCells.x(i)) <= 2 && Math.abs(PlatformCells.z(i)) <= 2);
			seen.add(i);
		}
		assertEquals(25, seen.size());
		assertEquals(0, PlatformCells.x(PlatformCells.MIDDLE));
		assertEquals(0, PlatformCells.z(PlatformCells.MIDDLE));
	}

	@Test
	void turnsLikeWhatIsDrawn() {
		for (int quarters = -3; quarters < 7; quarters++) {
			Matrix4f drawn = new Matrix4f().rotationY(-quarters * (float) Math.PI / 2);
			for (int i = 0; i < PlatformCells.COUNT; i++) {
				int x = PlatformCells.x(i), z = PlatformCells.z(i);
				Vector3f at = drawn.transformPosition(new Vector3f(x, 0, z));
				assertEquals(at.x, PlatformCells.turnedX(x, z, quarters), 1e-4f);
				assertEquals(at.z, PlatformCells.turnedZ(x, z, quarters), 1e-4f);
			}
			// Where its rig has each hatch, whichever way it is turned.
			for (int hatch = 0; hatch < 4; hatch++) {
				Vector3f corner = drawn.transformPosition(PlatformRig.corner(hatch));
				assertEquals(hatch, PlatformCells.hatch(Math.round(corner.x), Math.round(corner.z), quarters));
			}
			assertEquals(-1, PlatformCells.hatch(0, 2, quarters));
			assertEquals(-1, PlatformCells.hatch(1, 1, quarters));
		}
	}

	@Test
	void gapesOnlyBetweenTheLeavesAndTheRack() {
		for (int hatch = 0; hatch < 4; hatch++) {
			boolean gaped = false;
			for (float t = 0; t <= 160; t += 0.5f) {
				boolean gapes = PlatformCells.gapes(hatch, t);
				if (gapes) assertTrue(PlatformRig.hatch(hatch, t) > 0f);
				gaped |= gapes;
			}
			assertTrue(gaped);
			assertFalse(PlatformCells.gapes(hatch, 0f));
			assertFalse(PlatformCells.gapes(hatch, 25f));
			assertFalse(PlatformCells.gapes(hatch, 160f));
		}
		assertTrue(PlatformCells.gapes(0, 60f), "down again for the helmet");
	}
}
