package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.PlatformRig.Load;
import com.mcumod.core.suit.RingWalk.Way;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class RingRigTest {

	private static List<SuitPiece> walked(RingWalk walk, Way way, int towards, float... places) {
		walk.start(way, towards);
		List<SuitPiece> moved = new ArrayList<>();
		for (float at : places) moved.addAll(walk.walk(at * towards));
		return moved;
	}

	@Test
	void everyPieceComesOnceFromBothEnds() {
		RingWalk walk = new RingWalk();
		for (int towards = -1; towards <= 1; towards += 2) {
			assertEquals(List.of(SuitPiece.BOOTS, SuitPiece.LEGS, SuitPiece.CHEST, SuitPiece.HELMET).stream().sorted().toList(), walked(walk, Way.ON, towards, -4.5f, -3, -1.4f, 0, 1.3f, 1.3f, 3, 4).stream().sorted().toList());
			assertTrue(walk.isDone());
			assertEquals(4, walked(walk, Way.OFF, towards, -4.5f, 4).size(), "even in one leap");
		}
	}

	@Test
	void bothWaysHaveTheirOrder() {
		RingWalk walk = new RingWalk();
		List<SuitPiece> on = new ArrayList<>(), off = new ArrayList<>();
		walk.start(Way.ON, 1);
		for (float z = -4.5f; z < 4.5f; z += 0.1f) on.addAll(walk.walk(z));
		walk.start(Way.OFF, 1);
		for (float z = -4.5f; z < 4.5f; z += 0.1f) off.addAll(walk.walk(z));
		assertEquals(SuitPiece.HELMET, on.getLast());
		assertEquals(SuitPiece.HELMET, off.getFirst());
		assertEquals(SuitPiece.CHEST, on.get(2));
		assertEquals(SuitPiece.CHEST, off.get(1));
	}

	@Test
	void itStopsWithThemAndNeverGoesBack() {
		RingWalk walk = new RingWalk();
		assertEquals(2, walked(walk, Way.ON, 1, -4.5f, -1.4f).size());
		float so = walk.walked();
		assertTrue(walk.walk(-1.4f).isEmpty() && walk.walk(-4f).isEmpty() && walk.walk(-1.4f).isEmpty());
		assertEquals(so, walk.walked());
		walk.restore(Way.ON, 1, so - 0.4f);
		assertEquals(so, walk.walked(), "what the server says a moment late");
	}

	@Test
	void oneComesInAtAnEnd() {
		assertEquals(1, RingWalk.enters(-4.4f));
		assertEquals(-1, RingWalk.enters(4.4f));
		assertEquals(0, RingWalk.enters(0f));
		assertEquals(0, RingWalk.enters(-2f));
	}

	@Test
	void theArmsReachWhatTheyHoldAndNothingLeaps() {
		for (float side : new float[]{-0.2f, 0f, 0.2f}) {
			Vector3f off = new Vector3f(side, 0f, 0f);
			List<PlatformRig.Arm> before = null;
			for (float t = 0f; t <= RingWalk.LENGTH; t += 0.05f) {
				List<PlatformRig.Arm> now = new ArrayList<>();
				for (int which = 0; which < RingRig.ARMS; which++) {
					PlatformRig.Arm arm = RingRig.FILM.arm(which, t, off);
					now.add(arm);
					assertTrue(arm.bones().reached(), "arm " + which + " at " + t + ", " + side + " aside, is short of " + arm.bones().tip());
					if (before != null) for (Vector3f[] ends : new Vector3f[][]{{arm.bones().tip(), before.get(which).bones().tip()}, {arm.bones().elbow(), before.get(which).bones().elbow()}}) {
						assertTrue(ends[0].distance(ends[1]) < 0.3f, "arm " + which + " leaps by " + ends[0].distance(ends[1]) + " at " + t);
					}
				}
				before = now;
			}
		}
	}

	@Test
	void theLoadsWaitInsideTheRing() {
		for (Load load : Load.values()) for (String limb : new String[]{"right_leg", "left_leg", "body"}) for (float t = 0f; t < RingRig.FILM.taken(load); t += 0.1f) {
			if (load != Load.LEGS && !limb.equals("body")) continue;
			Vector3f middle = load.middle();
			if (load == Load.LEGS && !limb.equals("body")) middle.x = (limb.equals("right_leg") ? 2 : -2) * PlatformRig.PIXEL;
			Vector3f at = RingRig.FILM.place(load, limb, t).transformPosition(middle);
			assertTrue(Math.hypot(at.x, at.y - RingRig.HEIGHT) < RingRig.INSIDE, load + " " + limb + " waits at " + at);
			assertTrue(at.y > 0f, load + " is under the floor");
		}
	}

	@Test
	void eachPieceIsOnOnceItsLastPlateHasShut() {
		for (Load load : Load.values()) {
			assertTrue(RingRig.FILM.taken(load) < RingRig.FILM.there(load) && RingRig.FILM.there(load) < RingRig.FILM.shut(load) && RingRig.FILM.shut(load) < RingWalk.DONE);
			for (int plate = 0; plate < load.plates; plate++) assertEquals(0f, RingRig.FILM.open(load, plate, RingRig.FILM.shut(load) + 1e-3f), 1e-3f);
		}
		assertEquals(RingRig.worn(SuitPiece.BOOTS), RingRig.worn(SuitPiece.LEGS));
		assertTrue(RingRig.worn(SuitPiece.CHEST) >= RingRig.FILM.shut(Load.TORSO) && RingRig.worn(SuitPiece.CHEST) >= RingRig.FILM.shut(Load.RIGHT_ARM));
	}
}
