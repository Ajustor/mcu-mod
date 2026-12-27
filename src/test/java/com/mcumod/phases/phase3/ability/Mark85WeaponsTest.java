package com.mcumod.phases.phase3.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The rules of the Mark 85 that need no world. */
class Mark85WeaponsTest {

	/** What is left of a blow behind that much armour, toughness aside. */
	private static float behind(float damage, float armour) {
		return damage * (1 - Math.min(20, armour) / 25f);
	}

	@Test
	void theBladeGoesThroughPartOfTheArmour() {
		assertEquals(10f, Mark85Weapons.through(10, 0, 0.45f), 1e-4);
		assertEquals(10f, Mark85Weapons.through(10, 15, 0f), 1e-4);
		for (float armour : new float[]{2, 10, 20}) {
			float usual = behind(10, armour), blade = behind(Mark85Weapons.through(10, armour, Mark85Weapons.THROUGH), armour);
			assertEquals(10 - (10 - usual) * (1 - Mark85Weapons.THROUGH), blade, 1e-3, "armour " + armour);
			assertTrue(blade < 10);
		}
		assertEquals(Mark85Weapons.through(10, 20, 0.45f), Mark85Weapons.through(10, 200, 0.45f)); // a golem of armour is no more than a full suit
	}

	@Test
	void theCollectorTakesItsTime() {
		assertTrue(Mark85Weapons.GATHERS >= 20 && Mark85Weapons.FIRES >= 8);
		assertTrue(Mark85Weapons.STRUCK_RANGE > Mark85Weapons.BEAM_RANGE && Mark85Weapons.STRUCK_WIDTH > Mark85Weapons.BEAM_WIDTH);
	}
}
