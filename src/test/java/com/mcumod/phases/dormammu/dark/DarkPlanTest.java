package com.mcumod.phases.dormammu.dark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.mcumod.phases.dormammu.dark.DarkPlan.Mat;
import org.junit.jupiter.api.Test;

class DarkPlanTest {

	/** One can walk all over the islet: flat, whole, and free above. */
	@Test
	void theIsletIsFlatAndWhole() {
		for (int x = -DarkPlan.RADIUS; x <= DarkPlan.RADIUS; x++) for (int z = -DarkPlan.RADIUS; z <= DarkPlan.RADIUS; z++) {
			if (Math.hypot(x, z) > DarkPlan.RADIUS) continue;
			DarkPlan.Column column = DarkPlan.column(x, z);
			assertNotEquals(Mat.AIR, column.at(DarkPlan.FLOOR - 1), x + " " + z);
			for (int up = 0; up < 4; up++) assertEquals(Mat.AIR, column.at(DarkPlan.FLOOR + up), x + " " + up + " " + z);
		}
	}

	/** From where one arrives to the way out, without a jump. */
	@Test
	void theWayOutCanBeWalked() {
		for (int z = DarkPlan.ARRIVAL_Z; z <= DarkPlan.EXIT_Z; z++) for (int x = -1; x <= 1; x++) {
			DarkPlan.Column column = DarkPlan.column(x, z);
			assertNotEquals(Mat.AIR, column.at(DarkPlan.FLOOR - 1), x + " " + z);
			for (int up = 0; up < 3; up++) assertEquals(Mat.AIR, column.at(DarkPlan.FLOOR + up), x + " " + z);
		}
	}

	/** Nothing hides the north, and nothing to land on under the islet before one is brought back. */
	@Test
	void theNorthIsEmpty() {
		for (int x = -30; x <= 30; x += 2) for (int z = -90; z <= -30; z += 2) {
			DarkPlan.Column column = DarkPlan.column(x, z);
			for (int y = DarkPlan.LOWEST; y <= DarkPlan.HIGHEST; y += 2) assertEquals(Mat.AIR, column.at(y), x + " " + y + " " + z);
		}
	}
}
