package com.mcumod.phases.phase3.vormir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.vormir.VormirPlan.Mat;
import org.junit.jupiter.api.Test;

class VormirPlanTest {

	private static boolean solid(Mat mat) {
		return mat != Mat.AIR && mat != Mat.WATER;
	}

	/** Twice the height one stands at, from the top down. */
	private static int stand(int x, int z) {
		VormirPlan.Column column = VormirPlan.column(x, z);
		for (int y = Math.min(column.top(), VormirPlan.SUMMIT + 3); y > VormirPlan.LOWEST; y--) {
			Mat mat = column.at(y);
			if (solid(mat)) return mat == Mat.SLAB ? y * 2 + 1 : y * 2 + 2;
		}
		throw new AssertionError("nothing at " + x + " " + z);
	}

	@Test
	void theWholePathIsWalkedWithoutAJump() {
		for (int x = -2; x <= 2; x++) {
			for (int z = VormirPlan.ARRIVAL_Z; z > VormirPlan.ALTAR_Z + 2; z--) {
				int step = stand(x, z - 1) - stand(x, z);
				assertTrue(Math.abs(step) <= 1, "a step of " + step + " halves at " + x + " " + z);
			}
			assertEquals(VormirPlan.SUMMIT * 2, stand(x, 5));
		}
	}

	@Test
	void oneArrivesOnFirmGroundWithTheKeeperBeside() {
		for (int x = -6; x <= 6; x++) for (int z = VormirPlan.ARRIVAL_Z - 5; z <= VormirPlan.ARRIVAL_Z + 6; z++) assertEquals(VormirPlan.FOOT * 2, stand(x, z), x + " " + z);
	}

	@Test
	void theAltarIsAtTheEdgeOfASheerFall() {
		assertEquals(Mat.ALTAR, VormirPlan.column(0, VormirPlan.ALTAR_Z).at(VormirPlan.SUMMIT));
		VormirPlan.Column fall = VormirPlan.column(0, VormirPlan.ALTAR_Z - 6);
		for (int y = VormirPlan.WATER + 2; y < VormirPlan.HIGHEST; y++) assertEquals(Mat.AIR, fall.at(y), "at " + y);
	}

	@Test
	void oneWakesUpInShallowWater() {
		VormirPlan.Column pool = VormirPlan.column(VormirPlan.POOL_X, VormirPlan.POOL_Z);
		assertEquals(Mat.WATER, pool.at(VormirPlan.WATER - 1));
		assertTrue(solid(pool.at(VormirPlan.WATER - 3)));
		assertEquals(Mat.AIR, pool.at(VormirPlan.WATER));
	}

	@Test
	void nothingIsCutOffAtTheTop() {
		for (int x = -160; x <= 160; x += 3) for (int z = -160; z <= 200; z += 3) {
			VormirPlan.Column column = VormirPlan.column(x, z);
			assertTrue(column.top() < VormirPlan.HIGHEST || column.at(VormirPlan.HIGHEST) == Mat.AIR, x + " " + z);
		}
	}
}
