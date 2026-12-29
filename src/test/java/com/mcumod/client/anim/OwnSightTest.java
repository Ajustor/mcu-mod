package com.mcumod.client.anim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.anim.OwnSight.Arms;
import com.mcumod.client.anim.OwnSight.Mount;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** What is fired leaves the very spot of the screen where the weapon is, whatever the field of view, and nothing of it hides what one aims at. */
class OwnSightTest {

	private static final float HANDS = 70;
	private static final float[] FIELDS = {30, 50, 70, 90, 110};

	private static Vector3f palm(int side, float kick) {
		return OwnSight.arm(side, 0, kick).transformPosition(OwnSight.along(side, 10));
	}

	private static Vector3f place(Mount mount) {
		return mount.isHand() ? palm(mount.side, 0) : mount.place();
	}

	/** Where the world's own lens shows a point given from the camera along the axes of the world. */
	private static Vector2f shown(Vector3f away, Matrix4f view, Matrix4f bob, float field) {
		Vector3f at = bob.transformPosition(view.transformPosition(new Vector3f(away)));
		double far = -at.z * Math.tan(Math.toRadians(field / 2));
		return new Vector2f((float) (at.x / far), (float) (at.y / far));
	}

	@Test
	void sameSpotWithAnyFieldOfView() {
		Matrix4f view = new Matrix4f().rotateX(0.4f).rotateY(2.1f), still = new Matrix4f(), walking = new Matrix4f().translate(0.05f, -0.08f, 0).rotateZ(0.05f).rotateX(0.08f);
		for (Matrix4f bob : new Matrix4f[]{still, walking}) for (Mount mount : Mount.values()) for (float field : FIELDS) {
			Vector3f held = bob.transformPosition(place(mount), new Vector3f()), away = OwnSight.world(view, bob, held, OwnSight.lens(field, HANDS));
			Vector2f hands = OwnSight.screen(held), world = shown(away, view, bob, field);
			assertEquals(hands.x, world.x, 1e-3, mount + " at " + field);
			assertEquals(hands.y, world.y, 1e-3, mount + " at " + field);
			if (bob != still) continue; // taken nearer, it only stays there while the view is still: a hair away otherwise
			Vector2f near = shown(away.mul(OwnSight.nearer(away, 0.6f)), view, bob, field);
			assertEquals(hands.x, near.x, 1e-3, mount + " nearer, at " + field);
			assertEquals(hands.y, near.y, 1e-3, mount + " nearer, at " + field);
		}
	}

	@Test
	void theUsualLensChangesNothing() {
		assertEquals(1, OwnSight.lens(HANDS, HANDS), 1e-6);
		assertTrue(OwnSight.lens(30, HANDS) < 0.4f && OwnSight.lens(110, HANDS) > 2);
	}

	@Test
	void oneSideIsTheOtherInAMirror() {
		for (float kick : new float[]{-1, 0, 1}) for (float reach : new float[]{0, 10, 24.5f}) {
			Vector3f right = OwnSight.arm(1, 0, kick).transformPosition(OwnSight.along(1, reach)), left = OwnSight.arm(-1, 0, kick).transformPosition(OwnSight.along(-1, reach));
			assertEquals(right.x, -left.x, 1e-5);
			assertEquals(right.y, left.y, 1e-5);
			assertEquals(right.z, left.z, 1e-5);
		}
		assertEquals(Mount.RIGHT_SHOULDER.place().x, -Mount.LEFT_SHOULDER.place().x);
		assertEquals(Mount.SENTRY_1.place().x, -Mount.SENTRY_2.place().x);
		assertEquals(Mount.SENTRY_3.place().x, -Mount.SENTRY_4.place().x);
		assertSame(Mount.LEFT_HAND, Mount.hand(-1));
		assertSame(Mount.RIGHT_SHOULDER, Mount.shoulder(1));
		for (int i = 0; i < 4; i++) assertEquals(i % 2 == 0 ? 1 : -1, Mount.sentry(i).side);
	}

	/** Everything that fires is on the screen, in a window as narrow as 4:3 too, but for the chest. */
	@Test
	void weaponsAreSeen() {
		for (Mount mount : Mount.values()) {
			Vector2f at = OwnSight.screen(place(mount));
			assertTrue(mount == Mount.CHEST ? at.y < -1 : Math.abs(at.x) < 4 / 3f && Math.abs(at.y) < 1, mount + " " + at.x + " " + at.y);
			assertEquals(mount.side, (int) Math.signum(at.x), mount.name());
		}
	}

	@Test
	void lightsStayOffTheCrosshair() {
		for (Mount mount : Mount.values()) {
			Vector3f at = place(mount);
			float aside = (float) Math.hypot(at.x, at.y);
			assertTrue(aside > 0.4f, mount.name());
			assertTrue(OwnSight.glow(5, at) < aside, mount + ": a light of any size");
			assertTrue(OwnSight.beam(5, at) * 2.6f / 2 < aside, mount + ": a beam of any width");
			assertEquals(0.05f, OwnSight.glow(0.05f, at));
			assertEquals(0.05f, OwnSight.beam(0.05f, at));
		}
	}

	private static float box(Matrix4f arm, float side, float x0, float y0, float z0, float x1, float y1, float z1) {
		Vector3f[] corners = new Vector3f[8];
		for (int i = 0; i < 8; i++) corners[i] = arm.transformPosition(new Vector3f(side * ((i & 1) == 0 ? x0 : x1) / 16f, ((i & 2) == 0 ? y0 : y1) / 16f, ((i & 4) == 0 ? z0 : z1) / 16f));
		float nearest = Float.MAX_VALUE;
		for (int i = 0; i < 8; i++) for (int j = i + 1; j < 8; j++) nearest = Math.min(nearest, OwnSight.clearance(corners[i], corners[j]));
		return nearest;
	}

	@Test
	void armsStayOffTheCrosshair() {
		for (int side = -1; side <= 1; side += 2) for (float kick : new float[]{-1, 0, 1}) {
			Matrix4f arm = OwnSight.arm(side, 0, kick);
			float gauntlet = box(arm, side, -4, -3, -3, 2, 11, 3), cannon = box(arm, side, -4.5f, 4, -3.5f, 2.5f, 15.5f, 3.5f), blade = box(arm, side, -2, 10, -2, 0, 24.5f, 2);
			assertTrue(gauntlet > 0.25f, "gauntlet " + gauntlet + " thrown back by " + kick);
			assertTrue(cannon > 0.25f, "cannon " + cannon + " thrown back by " + kick);
			assertTrue(blade > 0.25f, "blade " + blade + " thrown back by " + kick);
		}
	}

	/** From the space of the model to that of the camera, see {@code OwnWeaponsView}. */
	private static Vector3f eyes(float[] leg, int at, int side) {
		return new Vector3f(side * leg[at] / 16f, -(leg[at + 1] + OwnSight.EYES) / 16f, leg[at + 2] / 16f);
	}

	private static float[] between(float[] from, float[] to, float part) {
		float[] leg = new float[6];
		for (int i = 0; i < 6; i++) leg[i] = from[i] + (to[i] - from[i]) * part;
		return leg;
	}

	@Test
	void theLegsOfTheSpiderPassBesideTheCrosshair() {
		float[][][] all = {SuitLimbs.IDLE, SuitLimbs.WALL, SuitLimbs.CEILING, SuitLimbs.GUARD, SuitLimbs.DRAWN, SuitLimbs.THRUST};
		for (float[][] from : all) for (float[][] to : all) for (int row = 0; row < 2; row++) for (int k = 0; k <= 8; k++) for (int side = -1; side <= 1; side += 2) {
			float[] leg = between(from[row], to[row], k / 8f);
			float near = OwnSight.clearance(eyes(leg, 0, side), eyes(leg, 3, side));
			assertTrue(near > 0.2f, "" + near);
		}
		// They come before one's eyes to strike and to guard.
		for (int row = 0; row < 2; row++) {
			Vector2f tip = OwnSight.screen(eyes(SuitLimbs.THRUST[row], 3, 1));
			assertTrue(Math.abs(tip.x) < 1 && Math.abs(tip.y) < 1);
		}
		assertTrue(Math.abs(OwnSight.screen(eyes(SuitLimbs.GUARD[1], 3, 1)).y) < 1);
	}

	@Test
	void theCannonsStayAtTheSides() {
		for (int i = 0; i < 4; i++) {
			Vector3f mouth = Mount.sentry(i).place(), back = new Vector3f(mouth).add(0, 0, 9.8f / 16);
			assertTrue(OwnSight.clearance(mouth, back) > 0.7f);
		}
	}

	/** The one the others see firing, whatever the main hand is. */
	@Test
	void oneArmIsTheOneWithTheGauntlet() {
		assertTrue(Arms.ONE.has(1, false) && !Arms.ONE.has(-1, false) && Arms.ONE.has(-1, true) && !Arms.ONE.has(1, true));
		for (boolean leftHanded : new boolean[]{false, true}) {
			assertTrue(Arms.BOTH.has(1, leftHanded) && Arms.BOTH.has(-1, leftHanded));
			assertTrue(Arms.RIGHT.has(1, leftHanded) && !Arms.RIGHT.has(-1, leftHanded));
			assertTrue(Arms.LEFT.has(-1, leftHanded) && !Arms.LEFT.has(1, leftHanded));
			assertTrue(!Arms.NONE.has(1, leftHanded) && !Arms.NONE.has(-1, leftHanded));
		}
	}

	@Test
	void upFastAndDownSlower() {
		float now = 0;
		now = OwnSight.raise(OwnSight.raise(now, true), true);
		assertEquals(1, now);
		assertEquals(1, OwnSight.raise(now, true));
		for (int i = 0; i < 4; i++) now = OwnSight.raise(now, false);
		assertEquals(0, now);
		assertEquals(0, OwnSight.raise(now, false));
	}

	@Test
	void shotsAndBlowsEnd() {
		assertEquals(1, OwnSight.kick(0));
		assertEquals(0, OwnSight.kick(-0.5f));
		assertEquals(0, OwnSight.kick(7));
		assertEquals(0, OwnSight.kick(1e9f));
		assertTrue(OwnSight.blow(2.5f) < -0.99f);
		assertEquals(0, OwnSight.blow(-1));
		assertEquals(0, OwnSight.blow(5));
		assertEquals(1, OwnSight.strays(0));
		assertEquals(0, OwnSight.strays(8));
		assertEquals(0, OwnSight.strays(60));
	}
}
