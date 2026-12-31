package com.mcumod.client.render.outworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.render.outworld.Stance.Turn;
import com.mcumod.phases.phase3.entity.Outworlder;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class StanceTest {

	private static final Stance REST = new Stance(Turn.NONE, Turn.NONE, Turn.NONE, 0, 0), UP = new Stance(new Turn(-2, 0, 0), Turn.NONE, Turn.NONE, 0.4f, 0), DOWN = new Stance(new Turn(-1, 0, 0), Turn.NONE, Turn.NONE, -0.4f, 0.2f);

	private static void near(Vector3f expected, Vector3f actual) {
		assertTrue(expected.distance(actual) < 0.01f, expected + " expected, not " + actual);
	}

	@Test
	void anArmRaisedInFrontHasItsHandThere() {
		near(new Vector3f(-5, 2, -9), Stance.at(new Vector3f(-5, 2, 0), new Turn((float) -Math.PI / 2, 0, 0), new Vector3f(0, 9, 0)));
	}

	/** Wherever it is, on that side or across the chest. */
	@Test
	void theOtherHandGoesWhereItIsAsked() {
		Vector3f shoulder = new Vector3f(5, 2, 0);
		for (Vector3f point : new Vector3f[]{new Vector3f(5, 11, 0), new Vector3f(-2, 1, -8), new Vector3f(0, 8, -6), new Vector3f(9, -3, 4)})
			near(point, Stance.at(shoulder, Stance.reach(shoulder, point), new Vector3f(0, point.distance(shoulder), 0)));
	}

	@Test
	void aShoulderGoesWithTheHandButNotFar() {
		Vector3f shoulder = new Vector3f(5, 2, 0);
		assertEquals(0, Stance.lean(shoulder, new Vector3f(5, 8, 0)).length(), 0.001f);
		near(new Vector3f(0, 0, -1), Stance.lean(shoulder, new Vector3f(5, 2, -11)));
		near(new Vector3f(0, 0, -2), Stance.lean(shoulder, new Vector3f(5, 2, -30)));
	}

	@Test
	void aBlowStartsAndEndsAtRestAndLandsInTime() {
		int sign = Outworlder.STRIKE_SIGN, lasts = Outworlder.STRIKE_LASTS;
		assertEquals(REST, Stance.blow(0, sign, lasts, REST, UP, DOWN));
		assertEquals(UP.right().x(), Stance.blow(sign - Stance.FALLS + 0.99f, sign, lasts, REST, UP, DOWN).right().x(), 0.01f);
		assertEquals(DOWN, Stance.blow(sign + 1, sign, lasts, REST, UP, DOWN));
		assertEquals(REST, Stance.blow(lasts, sign, lasts, REST, UP, DOWN));
		// No jump from one tick to the next.
		for (float t = 0; t < lasts; t += 0.5f) {
			float moved = Math.abs(Stance.blow(t + 0.5f, sign, lasts, REST, UP, DOWN).right().x() - Stance.blow(t, sign, lasts, REST, UP, DOWN).right().x());
			assertTrue(moved < 0.45f, "at " + t + ": " + moved);
		}
	}

	@Test
	void aLeftArmLeftOutStaysSo() {
		Stance rifle = Stance.both(Turn.NONE, Turn.NONE, 0, 0);
		assertTrue(rifle.to(Stance.both(new Turn(1, 0, 0), Turn.NONE, 0, 0), 0.5f).isTwoHanded());
	}
}
