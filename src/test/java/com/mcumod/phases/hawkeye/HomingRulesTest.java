package com.mcumod.phases.hawkeye;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** An arrow that looks for somebody finds them, and never turns faster than it may. */
class HomingRulesTest {

	/** How near it gets to somebody who walks across. */
	private static double nearest(Vec3 from, Vec3 way, Vec3 target, Vec3 walks, double degrees) {
		Vec3 at = from, motion = way.normalize().scale(HomingRules.SPEED);
		double best = Double.MAX_VALUE;
		for (int i = 0; i < HomingRules.GIVES_UP; i++) {
			motion = HomingRules.steer(motion, target.subtract(at), degrees);
			for (int k = 1; k <= 10; k++) best = Math.min(best, at.add(motion.scale(k / 10.0)).distanceTo(target));
			at = at.add(motion);
			target = target.add(walks);
		}
		return best;
	}

	@Test
	void findsWhoeverItWasLetGoFor() {
		for (int off = -50; off <= 50; off += 10) // as far off as the three of a volley go
			 for (double away : new double[]{6, 12, 25, 45}) {
			double a = Math.toRadians(off);
			double near = nearest(Vec3.ZERO, new Vec3(Math.sin(a), 0.1, Math.cos(a)), new Vec3(0, 0, away), new Vec3(0.2, 0, 0), HomingRules.TURN);
			assertTrue(near < 0.5, off + " degrees off at " + away + " blocks: " + near);
		}
	}

	@Test
	void neverTurnsFasterThanItMay() {
		Vec3 motion = new Vec3(0, 0, HomingRules.SPEED);
		for (Vec3 to : new Vec3[]{new Vec3(1, 0, 0), new Vec3(0, 0, -1), new Vec3(-1, 2, -3), new Vec3(0, 1, 0)}) {
			Vec3 after = HomingRules.steer(motion, to, HomingRules.TURN_PLAYER);
			assertEquals(HomingRules.TURN_PLAYER, Math.toDegrees(Math.acos(after.normalize().dot(motion.normalize()))), 0.01);
			assertTrue(after.length() <= HomingRules.SPEED + 1.0e-9 && after.length() > 1);
		}
	}

	@Test
	void aPlayerWhoStepsAsideAtTheLastMomentIsMissed() {
		// Right in front of them, then three blocks to the side.
		assertTrue(nearest(Vec3.ZERO, new Vec3(0, 0, 1), new Vec3(3, 0, 4), new Vec3(0.3, 0, 0), HomingRules.TURN_PLAYER) > 1);
	}

	@Test
	void onlyTheEyeIsTheEye() {
		assertTrue(HomingRules.inTheEye(1.62, 1.62, 1.8));
		assertTrue(HomingRules.inTheEye(1.45, 1.62, 1.8));
		assertFalse(HomingRules.inTheEye(1.2, 1.62, 1.8));
		assertFalse(HomingRules.inTheEye(0.9, 1.62, 1.8));
		assertTrue(HomingRules.inTheEye(4.5, 4.86, 5.4)); // a giant has a larger one
	}
}
