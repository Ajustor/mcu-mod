package com.mcumod.phases.dormammu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.mcumod.phases.dormammu.entity.Kaecilius;
import com.mcumod.phases.dormammu.entity.KaeciliusRules;
import com.mcumod.phases.story.entity.Trooper;
import org.junit.jupiter.api.Test;

class KaeciliusRulesTest {

	private static final int THROW = Trooper.THROW, CALL = Kaecilius.CALL;

	@Test
	void whoeverFliesOverHimIsThrownAt() {
		for (double over : new double[]{5, 20, 30, 47}) for (double roll = 0; roll < 1; roll += 0.05) for (int before : new int[]{0, THROW, CALL}) {
			assertEquals(THROW, KaeciliusRules.choose(before, over, over, false, 0, roll));
			int angry = KaeciliusRules.choose(before, over, over, true, 0, roll);
			if (angry != THROW) assertEquals(CALL, angry);
			assertEquals(THROW, KaeciliusRules.choose(before, over, over, true, KaeciliusRules.COMPANY, roll));
		}
	}

	@Test
	void whoeverStandsOrJumpsIsFoughtAsBefore() {
		for (double over : new double[]{-20, 0, 1.3, KaeciliusRules.ALOFT}) for (double roll = 0; roll < 1; roll += 0.05) for (boolean second : new boolean[]{false, true}) {
			assertNotEquals(THROW, KaeciliusRules.choose(0, 6, over, second, 0, roll));
		}
	}
}
