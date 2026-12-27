package com.mcumod.core.energy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class EnergyRulesTest {

	private static final EnergyReserve.Rules RULES = new EnergyReserve.Rules(100, 2, 20, 0.5f);

	@Test
	void aBlowIsPaidThenRegainedAfterARest() {
		EnergyReserve hit = EnergyReserve.full(RULES, 0).struck(RULES, 100, 30);
		assertEquals(70, hit.chargeAt(RULES, 100));
		assertEquals(70, hit.chargeAt(RULES, 120));
		assertEquals(80, hit.chargeAt(RULES, 125));
		assertEquals(100, hit.chargeAt(RULES, 5000));
	}

	@Test
	void blowsThatFollowEachOtherKeepItFromRecharging() {
		EnergyReserve shield = EnergyReserve.full(RULES, 0);
		for (int i = 0; i < 9; i++) shield = shield.struck(RULES, 100 + i * 10, 10);
		assertTrue(shield.holds(RULES, 180));
		assertEquals(10, shield.chargeAt(RULES, 180), 1e-4);
		assertFalse(shield.struck(RULES, 190, 10).holds(RULES, 190));
	}

	@Test
	void brokenItIsGoneUntilHalfFull() {
		EnergyReserve broken = EnergyReserve.full(RULES, 0).struck(RULES, 100, 500);
		int absence = RULES.absence();
		assertEquals(45, absence);
		assertFalse(broken.holds(RULES, 100 + absence - 1));
		assertTrue(broken.holds(RULES, 100 + absence));
		assertEquals(0.5f, broken.left(RULES, 100 + absence), 1e-4);
		assertSame(broken, broken.struck(RULES, 110, 10), "nothing to strike while it is down");
		EnergyReserve again = broken.struck(RULES, 100 + absence, 10);
		assertEquals(40, again.charge(), 1e-4);
		assertFalse(again.broken());
	}

	@Test
	void onlyWhatComesFromOutsideMeetsTheSurface() {
		EnergySphere sphere = new EnergySphere(new Vec3(0, 0, 0), 10);
		Vec3 entry = sphere.entry(new Vec3(20, 0, 0), new Vec3(5, 0, 0));
		assertNotNull(entry);
		assertEquals(10, entry.x, 1e-9);
		assertNull(sphere.entry(new Vec3(5, 0, 0), new Vec3(20, 0, 0)), "from inside");
		assertNull(sphere.entry(new Vec3(20, 0, 0), new Vec3(11, 0, 0)), "too short");
		assertNull(sphere.entry(new Vec3(20, 0, 0), new Vec3(30, 0, 0)), "going away");
		assertNull(sphere.entry(new Vec3(20, 11, 0), new Vec3(-20, 11, 0)), "beside");
		assertNotNull(sphere.entry(new Vec3(200, 0, 0), new Vec3(-200, 0, 0)), "however fast");
	}

	@Test
	void thrownBackOutwards() {
		EnergySphere sphere = new EnergySphere(Vec3.ZERO, 10);
		Vec3 back = sphere.bounce(new Vec3(10, 0, 0), new Vec3(-2, 1, 0), 0.5);
		assertEquals(1, back.x, 1e-9);
		assertEquals(0.5, back.y, 1e-9);
		assertFalse(sphere.holds(sphere.surface(new Vec3(3, 0, 0), 0.1)));
	}

	@Test
	void theDomeIsNeverSeenToJump() {
		// While something is being unveiled or veiled, the surface in front of it is opaque.
		for (boolean up : new boolean[] {true, false}) {
			boolean before = EnergyFade.veils(up, 0);
			for (double t = 0; t < EnergyFade.MELTS + 40; t += 0.5) {
				boolean now = EnergyFade.veils(up, t);
				if (now != before) {
					assertEquals(1f, EnergyFade.flare(up, t), 1e-3f);
					assertEquals(1f, EnergyFade.edge(up, t), 1e-3f, "and whole");
				}
				before = now;
			}
			assertEquals(up ? 1f : 0f, EnergyFade.edge(up, 1000), 1e-6f);
			assertEquals(0f, EnergyFade.flare(up, 1000), 1e-6f);
		}
	}

	@Test
	void theDomeFollowsItsSourceAndItsReserve() {
		EnergyDome dome = EnergyDome.over(BlockPos.ZERO, Vec3.ZERO, 64, 16, 76, 56, EnergyDome.BLUE_VIOLET, RULES);
		assertTrue(dome.up(0));
		assertTrue(dome.veils(0));
		EnergyDome off = dome.power(1000, false);
		assertFalse(off.up(1000));
		assertEquals(5, off.turned(1005), 1e-9);
		assertTrue(off.veils(1000 + EnergyFade.FLARE - 1));
		assertFalse(off.veils(1000 + EnergyFade.FLARE));
		EnergyDome on = off.power(2000, true);
		assertTrue(on.up(2000));
		assertFalse(on.veils(2010));
		EnergyDome broken = on.struck(3000, 1000);
		assertFalse(broken.up(3000));
		assertTrue(broken.up(3000 + RULES.absence()), "comes back by itself");
		assertEquals(3, broken.turned(3003 + RULES.absence()), 1e-9);
	}
}
