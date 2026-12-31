package com.mcumod.client.render.outworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.render.outworld.KorathMoves.Gesture;
import com.mcumod.client.render.outworld.KorathMoves.Pose;
import com.mcumod.client.render.outworld.Stance.Turn;
import com.mcumod.phases.phase3.morag.KorathRules;
import com.mcumod.phases.story.entity.StoryBoss;
import com.mcumod.phases.story.entity.Trooper;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class KorathMovesTest {

	private static final Vector3f RIGHT = new Vector3f(-5, 2, 0), LEFT = new Vector3f(5, 2, 0);
	private static final Turn READY = new Turn(-0.52f, -0.30f, 0.10f), HELD = new Turn(0.72f, -0.75f, 0.10f);
	private static final Stance REST = new Stance(new Turn(-0.55f, -0.35f, 0.25f), new Turn(-0.55f, 0.35f, -0.25f), new Turn(-0.35f, 0, 0), 0, 0.05f);

	private static Gesture at(float p) {
		Vector3f fore = HELD.apply(Stance.FORE).add(Stance.at(RIGHT, READY, Stance.GRIP));
		return KorathMoves.gesture(p, RIGHT, LEFT, new Vector3f(), new Quaternionf(), READY, Stance.reach(LEFT, fore), HELD, REST);
	}

	private static Vector3f muzzle(Gesture one) {
		return one.turned().apply(new Vector3f(0, 0, -15)).add(one.rifle());
	}

	/** Where one piece takes the place of the other, both are in the same place. */
	@Test
	void theRifleIsAlreadyOnHisBackWhenItHangsThere() {
		Gesture last = at(KorathMoves.HUNG - 0.0005f);
		assertFalse(last.hung());
		assertTrue(at(KorathMoves.HUNG).hung());
		assertTrue(last.rifle().distance(KorathMoves.SLUNG) < 0.15f, "" + last.rifle());
		assertTrue(muzzle(last).distance(KorathMoves.ACROSS.apply(new Vector3f(0, 0, -15)).add(KorathMoves.SLUNG)) < 0.3f, "" + muzzle(last));
		assertTrue(Stance.at(RIGHT, last.right(), Stance.GRIP).distance(KorathMoves.SLUNG) < 2, "his hand is still on it");
	}

	@Test
	void itBeginsAndEndsAtRest() {
		Gesture first = at(0), last = at(1);
		assertTrue(first.rifle().distance(Stance.at(RIGHT, READY, Stance.GRIP)) < 0.01f && muzzle(first).distance(HELD.apply(new Vector3f(0, 0, -15)).add(first.rifle())) < 0.01f);
		assertEquals(READY, first.right());
		assertEquals(REST.right(), last.right());
		assertEquals(REST.left(), last.left());
		assertEquals(REST.held().x(), last.blade().x(), 0.001f);
		assertEquals(1, last.out());
		assertEquals(0, at(KorathMoves.GRASPED).out(), 0.01f);
	}

	/** Half a second, so it is quick: but nothing is ever somewhere else at once. */
	@Test
	void nothingJumps() {
		for (float t = 0; t < KorathRules.GESTURE; t += 0.25f) {
			Gesture one = at(t / KorathRules.GESTURE), next = at((t + 0.25f) / KorathRules.GESTURE);
			float hand = Stance.at(RIGHT, one.right(), Stance.GRIP).distance(Stance.at(RIGHT, next.right(), Stance.GRIP)), other = Stance.at(LEFT, one.left(), Stance.GRIP).distance(Stance.at(LEFT, next.left(), Stance.GRIP));
			assertTrue(hand < 2.2f && other < 2.2f, "at " + t + ": " + hand + " " + other);
			if (!next.hung()) assertTrue(muzzle(one).distance(muzzle(next)) < 7f, "at " + t + ": " + muzzle(one).distance(muzzle(next)));
		}
	}

	/** Over his shoulder and round his side, not through his chest. */
	@Test
	void theRifleGoesRoundHim() {
		for (float p = 0.02f; p < KorathMoves.HUNG; p += 0.01f) {
			Gesture one = at(p);
			for (float along = -13; along < 5; along += 1) {
				Vector3f point = one.turned().apply(new Vector3f(0, 0, along)).add(one.rifle());
				assertFalse(Math.abs(point.x) < 3.8f && point.y > 0.5f && point.y < 12 && Math.abs(point.z) < 1.8f, "at " + p + ", " + along + " along the barrel: " + point);
				assertFalse(Math.abs(point.x) < 3.8f && point.y > -7.5f && point.y < 0 && Math.abs(point.z) < 3.8f, "in his head at " + p + ", " + along);
			}
		}
	}

	@Test
	void theSameRoadBothWays() {
		assertEquals(0.25f, KorathMoves.drawn(KorathRules.DRAW, 3, 0, 0, true), 0.001f);
		assertEquals(0.25f, KorathMoves.drawn(KorathRules.SLING, 9, 0, 0, false), 0.001f);
		assertEquals(0.5f, KorathMoves.drawn(Trooper.STAGGER, 3, KorathRules.DRAW, 3, true), 0.001f);
		assertEquals(1, KorathMoves.drawn(Trooper.NONE, 0, KorathRules.DRAW, KorathRules.GESTURE, true));
		assertEquals(0, KorathMoves.drawn(Trooper.NONE, 5, Trooper.AIM, 40, false));
	}

	/** Whatever comes next begins at rest too. */
	@Test
	void whatHeDoesEndsAtRestAndNeverJumps() {
		int[][] all = {{KorathRules.SLASH, KorathRules.CUTS_LAST}, {KorathRules.OPEN, KorathRules.open(false)}, {Trooper.AWAKEN, StoryBoss.AWAKENS}, {KorathRules.LEAP, KorathRules.AIR}, {KorathRules.CROUCH, KorathRules.crouches(false)}};
		for (int[] one : all) {
			if (one[0] != KorathRules.LEAP && one[0] != KorathRules.CROUCH) assertEquals(new Pose(REST, 0, 0), KorathMoves.blades(one[0], one[1], false, REST));
			for (float t = 0; t < one[1]; t += 0.25f) {
				Pose now = KorathMoves.blades(one[0], t, false, REST), next = KorathMoves.blades(one[0], t + 0.25f, false, REST);
				assertTrue(Math.abs(now.stance().right().x() - next.stance().right().x()) < 0.4f && Math.abs(now.stance().left().x() - next.stance().left().x()) < 0.4f && Math.abs(now.low() - next.low()) < 0.5f, one[0] + " at " + t);
			}
		}
		assertEquals(KorathMoves.blades(KorathRules.CROUCH, KorathRules.crouches(true), true, REST), KorathMoves.blades(KorathRules.LEAP, 0, true, REST));
	}
}
