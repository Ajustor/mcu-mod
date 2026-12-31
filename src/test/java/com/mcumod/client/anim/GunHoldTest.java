package com.mcumod.client.anim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.anim.GunHold.Turn;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** In the axes of a model: y goes down, the front is -z, the left of whoever it is +x. */
class GunHoldTest {

	private static final Turn ARM = GunHold.CARRIED, GUN = GunHold.LOW, AIMS = GunHold.AIMED, AHEAD = GunHold.AHEAD;

	/** Where a direction of the item ends up, once laid along the arm by the game and turned in the hand. */
	private static Vector3f shown(Turn arm, Turn gun, Vector3f item) {
		Quaternionf all = arm.rotation().rotateX((float) -Math.PI / 2).rotateY((float) Math.PI).mul(GunHold.turned(arm, gun));
		return all.transform(new Vector3f(item));
	}

	private static void same(Vector3f wanted, Vector3f is) {
		assertTrue(wanted.distance(is) < 0.001f, "wanted " + wanted + ", got " + is);
	}

	@Test
	void theBarrelPointsWhereItIsTold() {
		same(new Vector3f(0, 0, -1), shown(AIMS, AHEAD, new Vector3f(0, 0, -1)));
		same(new Vector3f(0, -1, 0), shown(AIMS, AHEAD, new Vector3f(0, 1, 0))); // and is not upside down
		same(GUN.rotation().transform(new Vector3f(0, 0, -1)), shown(ARM, GUN, new Vector3f(0, 0, -1)));
	}

	@Test
	void carriedItGoesDownAcrossTheBody() {
		Vector3f barrel = shown(ARM, GUN, new Vector3f(0, 0, -1));
		assertTrue(barrel.y > 0.2f && barrel.x > 0.3f && barrel.z < -0.3f, "goes " + barrel);
		Vector3f other = shown(ARM.mirrored(true), GUN.mirrored(true), new Vector3f(0, 0, -1));
		same(new Vector3f(-barrel.x, barrel.y, barrel.z), other);
	}

	@Test
	void theOtherHandReachesIt() {
		for (boolean left : new boolean[]{false, true}) for (Turn[] one : new Turn[][]{{ARM, GUN}, {AIMS, AHEAD}}) {
			Vector3f holds = new Vector3f(left ? 5 : -5, 2, 0), other = new Vector3f(left ? -5 : 5, 2, 0);
			Vector3f fore = GunHold.fore(holds, one[0].mirrored(left), one[1].mirrored(left), left);
			Vector3f palm = GunHold.reach(other, fore).rotation().transform(new Vector3f(0, 10, 0)).add(other).add(GunHold.lean(other, fore));
			assertTrue(palm.distance(fore) < 1.5f, (left ? "left " : "right ") + palm + " for " + fore);
		}
	}

	@Test
	void fromCarriedToAimed() {
		assertEquals(0f, GunHold.smooth(-1f));
		assertEquals(1f, GunHold.smooth(2f));
	}
}
