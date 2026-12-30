package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SpiderTacticsTest {

	@Test
	void theFasterTheHarderUpToHalfMore() {
		assertEquals(1f, SpiderTactics.atSpeed(0), 1e-6);
		assertEquals(1f, SpiderTactics.atSpeed(0.28), 1e-6, "a run is worth nothing");
		assertTrue(SpiderTactics.atSpeed(0.8) > 1.2f && SpiderTactics.atSpeed(0.8) < 1.3f);
		assertEquals(1.5f, SpiderTactics.atSpeed(5), 1e-6);
	}

	@Test
	void theKickArrivesWhereItIsAimed() {
		Vec3 way = new Vec3(3, -5, -9), speed = SpiderTactics.leap(way, 1), at = Vec3.ZERO;
		for (int i = 0; i < Math.round(way.length()); i++) {
			at = at.add(speed);
			speed = new Vec3(speed.x * 0.985, (speed.y - 0.08) * 0.99, speed.z * 0.985);
		}
		assertTrue(at.distanceTo(way) < 1e-6, at.toString());
	}

	@Test
	void whatADodgeCosts() {
		assertEquals(0.7f, SpiderTactics.dodge(3, false), 1e-6);
		assertEquals(1.3f, SpiderTactics.dodge(0, true), 1e-6);
	}

	@Test
	void onlyShotsThatWouldTouchHimCome() {
		Vec3 him = new Vec3(0, 1, 0), pace = new Vec3(0, 0, 2);
		assertTrue(SpiderTactics.comes(new Vec3(0, 1, -8), pace, him));
		assertTrue(SpiderTactics.comes(new Vec3(1, 1.5, -8), pace, him));
		assertFalse(SpiderTactics.comes(new Vec3(3, 1, -8), pace, him), "beside him");
		assertFalse(SpiderTactics.comes(new Vec3(0, 1, 2), pace, him), "past him");
		assertFalse(SpiderTactics.comes(new Vec3(0, 1, -8), Vec3.ZERO, him), "stuck in a wall");
	}
}
