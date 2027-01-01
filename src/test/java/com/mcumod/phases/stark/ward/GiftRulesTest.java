package com.mcumod.phases.stark.ward;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GiftRulesTest {

	private static final Vec3 EYES = new Vec3(0, 1.6, 0), AHEAD = new Vec3(0, 0, 1);

	@Test
	void itIsForWhoeverOneLooksAt() {
		assertTrue(GiftRules.faces(EYES, AHEAD, new Vec3(0, 0.9, 3)));
		assertTrue(GiftRules.faces(EYES, AHEAD.scale(7), new Vec3(0.5, 1, 4)), "however long the look is");
	}

	@Test
	void neitherBehindNorBesideNorTooFar() {
		assertFalse(GiftRules.faces(EYES, AHEAD, new Vec3(0, 0.9, -3)));
		assertFalse(GiftRules.faces(EYES, AHEAD, new Vec3(3, 0.9, 1)));
		assertFalse(GiftRules.faces(EYES, AHEAD, new Vec3(0, 1.6, GiftRules.REACH + 0.1)));
	}
}
