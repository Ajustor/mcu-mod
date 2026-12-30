package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PodCatchUpTest {

	private static final Vector3f MIDDLE = new Vector3f(0f, 8f, 0f);

	/** Somewhere on a way of so many blocks a tick, that turns meanwhile. */
	private static Matrix4f way(float t, float pace) {
		return new Matrix4f().translate(pace * (t - 20f), 0.3f * t, -5f).rotateXYZ(0.02f * t, 0.05f * t, 0.4f).scale(PlatformRig.PIXEL);
	}

	private static Vector3f middle(Matrix4f pod) {
		return pod.transformPosition(new Vector3f(MIDDLE));
	}

	/** Two ticks behind, or going much faster than it is said to: from one tick to the next it is as if nothing had happened, and in the end nothing has. */
	@Test
	void nothingIsSeenOfADelay() {
		for (float[] one : new float[][]{{2f, 2f, 2f, 10f}, {-1f, 2f, 2f, 10f}, {12f, 3f, 1f, 20f}, {0f, 2.5f, 0f, 10f}}) {
			float ahead = one[0], fast = one[1], pace = one[2], takes = one[3];
			PodCatchUp late = new PodCatchUp();
			Matrix4f seen = way(20f, fast), should = way(20f + ahead, pace);
			Vector3f faster = new Vector3f(fast - pace, 0f, 0f);
			late.begins(seen, should, faster, takes);
			assertFalse(PodCatchUp.differs(seen, late.seen(should, 0f, 1f)), "it begins where it was seen");
			Vector3f before = middle(seen), speed = new Vector3f(fast, 0.3f, 0f);
			for (int tick = 0; tick < takes + 3; tick++) {
				for (int part = 1; part <= 4; part++) {
					Matrix4f now = late.seen(way(20f + ahead + tick + part / 4f, pace), part / 4f, 1f);
					Vector3f goes = middle(now).sub(before).mul(4f);
					assertTrue(goes.distance(speed) < 0.45f * Math.max(1f, Math.abs(ahead) / 6f), ahead + " ahead, after " + tick + ": " + speed + " then " + goes);
					speed = goes;
					before = middle(now);
				}
				late.tick();
				if (tick + 1 >= takes) assertTrue(late.isOver() && late.seen(way(3f, pace), 0f, 1f).equals(way(3f, pace), 0f), "then it is where it is said to be");
			}
		}
	}

	/** The suit touches them: it is where they are, whatever is left. */
	@Test
	void againstTheirBackItIsNowhereElse() {
		PodCatchUp late = new PodCatchUp();
		late.begins(way(3f, 2f), way(5f, 2f), new Vector3f(), 10f);
		assertTrue(late.seen(way(5f, 2f), 0f, 0f).equals(way(5f, 2f), 0f));
		assertEquals(PodCatchUp.blocks(way(3f, 2f), way(5f, 2f)) / 2f, PodCatchUp.blocks(late.seen(way(5f, 2f), 0f, 0.5f), way(5f, 2f)), 1e-3f);
		late.stops();
		assertTrue(late.isOver());
	}

	/** What the pod is drawn with around somebody: the same place, whoever says it. */
	@Test
	void itIsDrawnThereAroundThem() {
		Matrix4f body = PodFlight.standing(40f), seen = way(4f, 1f);
		for (float t : new float[]{0f, 6f, 15f}) {
			PodRig.Load load = new PodRig.Load(PodRig.Load.WHOLE.pieces(), new Vector3f(0f, -1f, 0f), 0.7f);
			Matrix4f late = new Matrix4f(body).invert().mul(seen).mul(PodRig.place(PodRig.Shell.HULL, t, new Matrix4f(), load).invert());
			Matrix4f drawn = PodRig.place(PodRig.Shell.HULL, t, body, new PodRig.Load(load.pieces(), load.up(), load.turn(), late));
			assertTrue(drawn.equals(seen, 1e-3f), "at " + t);
		}
	}

	/** Told late that it went elsewhere, it turns there without a jolt; what is nearly nothing takes no longer than before. */
	@Test
	void theFartherOffTheLonger() {
		assertEquals(PodCatchUp.TICKS, PodCatchUp.takes(0.5f, 0.3f));
		assertEquals(PodCatchUp.LONGEST, PodCatchUp.takes(60f, 5f));
		for (float off = 0f; off <= 12f; off += 1f) for (float faster = 0f; faster <= 2.5f; faster += 0.25f) {
			float takes = PodCatchUp.takes(off, faster), before = faster, at = off;
			for (int t = 1; t <= takes; t++) {
				float now = PodFlight.slip(t, off, faster, takes);
				assertEquals(before, now - at, 1.05f, off + " blocks, " + faster + " a tick, after " + t);
				before = now - at;
				at = now;
			}
		}
	}
}
