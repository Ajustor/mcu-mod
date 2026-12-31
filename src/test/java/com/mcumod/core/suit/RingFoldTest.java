package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.PlatformRig.Load;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class RingFoldTest {

	private static final Vector3f MIDDLE = new Vector3f();

	private static List<Vector3f> frame(float out) {
		List<Vector3f> all = new ArrayList<>();
		RingParts.frame(out, (model, at) -> {
			if (!model.equals("bogie")) all.add(at.transformPosition(new Vector3f()));
		});
		return all;
	}

	@Test
	void nothingOfItIsSeenAtRest() {
		RingParts.frame(0f, (model, at) -> assertTrue(false, model));
		RingParts.arms(0f, MIDDLE, 0f, (model, at) -> assertTrue(false, model), (which, arm, out) -> assertTrue(false, "arm " + which));
		RingFold fold = new RingFold().set(0f, MIDDLE);
		for (Load load : Load.values()) for (String limb : new String[]{"body", "left_leg", "right_leg"}) assertEquals(0f, fold.place(load, limb, 0f).determinant(), load + " " + limb);
	}

	@Test
	void nothingComesOutThroughTheFloorAndMoreOfItEachTime() {
		int before = 0;
		for (float out = 0f; out <= 1f; out += 0.02f) {
			List<Vector3f> now = frame(out);
			assertTrue(now.size() >= before, "less of it at " + out);
			before = now.size();
			for (Vector3f at : now) assertTrue(at.y > -0.15f, "a segment " + at + " at " + out);
			float moment = out;
			RingParts.arms(0f, MIDDLE, out, (model, at) -> assertTrue(at.transformPosition(new Vector3f()).y > -0.15f, model + " at " + moment), (which, arm, much) -> { });
		}
		assertEquals(RingRig.SEGMENTS, frame(1f).size());
	}

	@Test
	void onceItStandsItIsTheRingItWas() {
		RingFold fold = new RingFold().set(1f, MIDDLE);
		for (Load load : Load.values()) for (float t = 0f; t < RingWalk.DONE; t += 0.1f) assertTrue(fold.place(load, "body", t).equals(RingRig.FILM.place(load, "body", t), 1e-6f), load + " at " + t);
		int[] arms = {0};
		RingParts.arms(0f, MIDDLE, 1f, (model, at) -> { }, (which, arm, out) -> {
			arms[0]++;
			assertEquals(1f, out);
			assertTrue(arm.bones().tip().equals(RingRig.FILM.arm(which, 0f, MIDDLE).bones().tip(), 1e-5f));
		});
		assertEquals(RingRig.ARMS, arms[0]);
	}

	/** Going back under the floor while somebody has it on does not take the suit off them. */
	@Test
	void whatIsOnThemStaysOnThem() {
		RingFold fold = new RingFold().set(0.5f, MIDDLE);
		for (Load load : Load.values()) assertTrue(fold.place(load, "body", RingWalk.DONE).equals(new Matrix4f(RingRig.FILM.place(load, "body", RingWalk.DONE)), 1e-6f), load.toString());
	}
}
