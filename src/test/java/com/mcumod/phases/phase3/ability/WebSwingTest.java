package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WebSwingTest {

	/** A web may stick a long way off and be cut short, so as not to drag one's feet: whoever hangs from it is not taken for somebody who left. */
	@Test
	void aLineShotFromFarAwayHolds() {
		for (double shot = 5; shot <= SpiderAbilities.SWING_RANGE; shot += 2.5) for (double length = 3; length <= shot; length += 1) for (int up = 10; up <= 80; up += 10) {
			Vec3 anchor = new Vec3(0, shot * Math.sin(Math.toRadians(up)), -shot * Math.cos(Math.toRadians(up))), at = Vec3.ZERO, speed = Vec3.ZERO;
			for (int tick = 1; tick <= 400; tick++) {
				double away = anchor.distanceTo(at) + 1.8; // from the feet, and not from the hands
				assertTrue(WebSwing.holds(away, length, tick), away + " from the end of a line of " + length + ", shot from " + shot + ", after " + tick + " ticks");
				speed = WebSwing.step(speed, anchor.subtract(at), length, new Vec3(0, 0, -1));
				at = at.add(speed);
				speed = new Vec3(speed.x, speed.y - 0.08, speed.z);
			}
		}
	}

	@Test
	void whoeverWasTakenElsewhereLetsGo() {
		assertFalse(WebSwing.holds(200, 20, 1));
		assertFalse(WebSwing.holds(40, 20, 400));
		assertTrue(WebSwing.holds(30, 20, 400), "a line may be let out a little");
	}
}
