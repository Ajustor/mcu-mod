package com.mcumod.phases.phase3.nidavellir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.mcumod.phases.phase3.nidavellir.NidavellirPlan.Mat;
import org.junit.jupiter.api.Test;

class NidavellirPlanTest {

	private static final int G = NidavellirPlan.GROUND, Z = NidavellirPlan.FORGE_Z;

	@Test
	void oneArrivesOnFirmGround() {
		for (int x = -1; x <= 1; x++) for (int z = Z + 5; z <= Z + 7; z++) {
			assertNotEquals(Mat.AIR, NidavellirPlan.at(x, G - 1, z));
			assertNotEquals(Mat.LAVA, NidavellirPlan.at(x, G - 1, z));
			assertEquals(Mat.AIR, NidavellirPlan.at(x, G, z));
			assertEquals(Mat.AIR, NidavellirPlan.at(x, G + 1, z));
		}
	}

	@Test
	void theForgeIsComplete() {
		assertEquals(Mat.CRUCIBLE, NidavellirPlan.at(0, G + 1, NidavellirPlan.CRUCIBLE_Z));
		for (int side : new int[]{-1, 1}) assertEquals(Mat.HANDLE, NidavellirPlan.at(side * NidavellirPlan.HANDLE_X, G, NidavellirPlan.HANDLE_Z));
		assertEquals(Mat.CHEST, NidavellirPlan.at(NidavellirPlan.CHEST_X, G, NidavellirPlan.CHEST_Z));
		assertEquals(Mat.IRIS, NidavellirPlan.at(0, NidavellirPlan.STAR_Y, NidavellirPlan.IRIS_Z));
	}

	@Test
	void nothingStandsBetweenTheStarAndTheCrucible() {
		double fromY = NidavellirPlan.STAR_Y + 0.5, toY = G + 2.4, from = NidavellirPlan.STAR + 2, to = NidavellirPlan.CRUCIBLE_Z;
		for (double z = from; z < to; z += 0.25) {
			double y = fromY + (toY - fromY) * (z - from) / (to - from);
			Mat mat = NidavellirPlan.at(0, (int) Math.floor(y), (int) Math.floor(z));
			if ((int) Math.floor(z) != NidavellirPlan.IRIS_Z) assertEquals(Mat.AIR, mat, "at " + y + ", " + z);
		}
	}

	@Test
	void lavaStaysInItsChannels() {
		for (int x = -14; x <= 14; x++) for (int z = Z - 15; z <= Z + 14; z++) {
			if (NidavellirPlan.at(x, G - 1, z) != Mat.LAVA) continue;
			for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}}) {
				assertNotEquals(Mat.AIR, NidavellirPlan.at(x + d[0], G - 1 + d[1], z + d[2]), "beside " + x + ", " + z);
			}
		}
	}
}
