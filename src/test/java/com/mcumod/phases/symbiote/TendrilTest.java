package com.mcumod.phases.symbiote;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class TendrilTest {

	private static final Vector3f FROM = new Vector3f(1, 2, 3), OUT = new Vector3f(0, 0, -1), TO = new Vector3f(4, 1, -6);

	private static Tendril shaped(float reach) {
		Tendril one = new Tendril();
		one.shape(FROM, OUT, TO, reach, 13.5f, 4);
		return one;
	}

	private static Vector3f joint(Tendril one, int i) {
		return new Vector3f(one.joints[3 * i], one.joints[3 * i + 1], one.joints[3 * i + 2]);
	}

	@Test
	void itLeavesWhereItGrows() {
		for (float reach : new float[] {0, 0.3f, 1}) assertEquals(0, joint(shaped(reach), 0).distance(FROM), 1e-4);
	}

	@Test
	void outItHoldsWhatItReaches() {
		assertEquals(0, joint(shaped(1), Tendril.LINKS).distance(TO), 1e-3);
	}

	@Test
	void drawnInNothingIsSeenOfIt() {
		for (int i = 0; i <= Tendril.LINKS; i++) assertEquals(0, joint(shaped(0), i).distance(FROM), 1e-4);
	}

	@Test
	void itsLinksAreAllAsLong() {
		for (float reach : new float[] {0.5f, 1}) {
			Tendril one = shaped(reach);
			float all = 0;
			for (int i = 0; i < Tendril.LINKS; i++) all += joint(one, i).distance(joint(one, i + 1));
			for (int i = 0; i < Tendril.LINKS; i++) assertEquals(all / Tendril.LINKS, joint(one, i).distance(joint(one, i + 1)), 0.05f * all / Tendril.LINKS);
		}
	}

	@Test
	void itGetsThinner() {
		Tendril one = shaped(1);
		assertEquals(1, one.thick[0], 1e-4);
		assertEquals(0.25f, one.thick[Tendril.LINKS], 1e-4);
		for (int i = 0; i < Tendril.LINKS; i++) assertTrue(one.thick[i] > one.thick[i + 1]);
	}

	@Test
	void everyScreenDrawsTheSame() {
		assertArrayEquals(shaped(0.7f).joints, shaped(0.7f).joints);
	}

	@Test
	void toWhereItAlreadyIs() {
		Tendril one = new Tendril();
		one.shape(FROM, OUT, FROM, 1, 3, 1);
		for (float f : one.joints) assertTrue(Float.isFinite(f));
	}
}
