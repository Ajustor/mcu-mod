package com.mcumod.phases.outriders.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OutriderNumbersTest {

	@Test
	void theHammerGoesOutAndComesBack() {
		assertEquals(0, OutriderNumbers.chain(0), 1e-9);
		double before = 0;
		for (int t = 1; t <= OutriderNumbers.CHAIN_OUT; t++) {
			assertTrue(OutriderNumbers.chain(t) > before);
			before = OutriderNumbers.chain(t);
		}
		assertEquals(1, before, 1e-9);
		boolean back = false;
		for (int t = OutriderNumbers.CHAIN_OUT + 1; t < 60; t++) {
			assertTrue(OutriderNumbers.chain(t) <= before + 1e-9);
			before = OutriderNumbers.chain(t);
			back |= before < 0;
		}
		assertTrue(back, "it is in his hand again");
		assertTrue(OutriderNumbers.chain(2 * OutriderNumbers.CHAIN_OUT + 6) < 0, "before he does anything else");
	}

	@Test
	void eachOfTheTwoHasSomethingForEveryDistanceAndDoesNotRepeatItself() {
		for (double away = 1; away < 40; away += 0.5) for (double dice = 0; dice < 1; dice += 0.05) {
			if (away > 4.2 && away < 8 && OutriderNumbers.giant(CullObsidian.SLAM, away, 0, dice) == CullObsidian.SLAM) throw new AssertionError("twice the same");
			if (away < 4.2) assertEquals(CullObsidian.SLAM, OutriderNumbers.giant(CullObsidian.SWEEP, away, 0, dice), "never two sweeps in a row");
			assertTrue(OutriderNumbers.lance(Proxima.THRUST, away, dice) != Proxima.THRUST || away >= 6);
			assertNotEquals(Proxima.DIVE, OutriderNumbers.lance(Proxima.DIVE, 10, dice));
		}
		Set<Integer> giant = new HashSet<>(), lance = new HashSet<>();
		for (double away = 1; away < 30; away++) for (double dice = 0; dice < 1; dice += 0.1) {
			giant.add(OutriderNumbers.giant(0, away, 0, dice));
			lance.add(OutriderNumbers.lance(0, away, dice));
		}
		assertEquals(Set.of(CullObsidian.SLAM, CullObsidian.SWEEP, CullObsidian.HURL), giant);
		assertEquals(Set.of(Proxima.BOLTS, Proxima.THRUST, Proxima.DIVE), lance);
	}

	@Test
	void whoeverIsTooHighForTheChainIsJumpedAt() {
		for (double dice = 0; dice < 1; dice += 0.05) for (int before : new int[]{0, CullObsidian.SLAM, CullObsidian.HURL}) {
			assertEquals(CullObsidian.SLAM, OutriderNumbers.giant(before, 30, 30, dice));
			assertEquals(CullObsidian.HURL, OutriderNumbers.giant(before, 12, 12, dice), "his chain goes there");
			assertEquals(CullObsidian.HURL, OutriderNumbers.giant(before, 30, 0, dice), "far, but on the ground");
		}
	}

	@Test
	void theGuardsNeverFinishALieutenant() {
		double left = OutriderNumbers.LANCE;
		for (int i = 0; i < 1000; i++) left -= OutriderNumbers.guards(8, left, OutriderNumbers.LANCE);
		assertEquals(OutriderNumbers.LANCE * OutriderNumbers.SPARED, left, 0.01);
		assertEquals(0, OutriderNumbers.guards(8, 5, OutriderNumbers.LANCE), "nor heal one who has less");
	}

	@Test
	void everyBlowIsAnnouncedAndLeavesTimeToStepAside() {
		for (int sign : new int[]{OutriderNumbers.CLAW_SIGN, OutriderNumbers.LEAP_SIGN, OutriderNumbers.SLAM_SIGN, OutriderNumbers.HAMMER_SIGN, OutriderNumbers.SWEEP_SIGN, OutriderNumbers.BOLT_SIGN, OutriderNumbers.THRUST_SIGN, OutriderNumbers.DIVE_SIGN}) {
			assertTrue(sign > OutriderNumbers.SET);
		}
		assertEquals(OutriderNumbers.GIANT, OutriderNumbers.health(OutriderNumbers.GIANT, 1));
		assertTrue(OutriderNumbers.health(OutriderNumbers.GIANT, 3) < 3 * OutriderNumbers.GIANT, "never as much as each of them alone");
	}
}
