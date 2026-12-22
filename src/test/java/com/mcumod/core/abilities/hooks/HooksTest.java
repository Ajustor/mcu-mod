package com.mcumod.core.abilities.hooks;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HooksTest {

	@Test
	void reflectBouncesOffWall() {
		Vec3 r = TrajectorySolver.reflect(new Vec3(1, 0, 1), new Vec3(-1, 0, 0));
		assertEquals(-1, r.x, 1e-9);
		assertEquals(1, r.z, 1e-9);
	}

	@Test
	void homingNeverExceedsMaxSpeed() {
		Vec3 v = TrajectorySolver.homing(Vec3.ZERO, new Vec3(100, 0, 0), 1.5);
		assertEquals(1.5, v.length(), 1e-9);
	}

	@Test
	void directionalBarrierCoversFrontOnly() {
		BarrierComponent shield = new BarrierComponent(BarrierComponent.Shape.DIRECTIONAL, 60, 0.8f, 5f);
		Vec3 facing = new Vec3(0, 0, 1);
		assertTrue(shield.covers(facing, new Vec3(0.3, 0, 1)));
		assertFalse(shield.covers(facing, new Vec3(0, 0, -1)));
		assertEquals(2f, shield.reduce(10f), 1e-6);
	}
}
