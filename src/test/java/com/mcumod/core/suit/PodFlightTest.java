package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.PodRig.Load;
import com.mcumod.core.suit.PodRig.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class PodFlightTest {

	private static final float P = PlatformRig.PIXEL, CLEAR = PodLaunch.CLEAR;

	/** Somebody on their feet or face down in a fall, their feet there, as PodPose has them. */
	private record Owner(float x, float y, float z, float yaw, boolean falls, float turn, float pace) {

		Matrix4f body() {
			return new Matrix4f().translation(x, y, z).rotateY((float) Math.toRadians(180f - yaw)).translate(0f, 0.9f, 0f).rotateX(falls ? (float) -Math.PI / 2 : 0f).translate(0f, -0.9f, 0f).scale(-P, -P, P).translate(0f, -24f, 0f);
		}

		Load load() {
			return new Load(Load.WHOLE.pieces(), falls ? new Vector3f(0f, 0f, 1f) : new Vector3f(0f, -1f, 0f), turn);
		}

		int crossing() {
			return PodFlight.crossing(body(), load());
		}

		Matrix4f at(float t) {
			return PodFlight.to(t, crossing(), body(), load(), pace);
		}
	}

	private static List<Owner> owners() {
		List<Owner> all = new ArrayList<>();
		for (float[] spot : new float[][]{{0, 0, -40}, {3, 0, -6}, {-25, 4, 12}, {40, -10, 20}, {0, 20, 25}}) for (float yaw = 0f; yaw < 360f; yaw += 45f) {
			all.add(new Owner(spot[0], spot[1], spot[2], yaw, false, 0f, 1f));
			all.add(new Owner(spot[0], spot[1], spot[2], yaw, false, 1.3f, 1f));
			all.add(new Owner(spot[0], spot[1] + 20, spot[2], yaw, true, 0f, 2.5f));
		}
		return all;
	}

	private static Vector3f middle(Matrix4f pod) {
		return pod.transformPosition(new Vector3f(0f, 8f, 0f));
	}

	private static float turned(Matrix4f a, Matrix4f b) {
		Quaternionf turn = a.getUnnormalizedRotation(new Quaternionf()).conjugate().mul(b.getUnnormalizedRotation(new Quaternionf()));
		return 2f * (float) Math.atan2(Math.sqrt(turn.x * turn.x + turn.y * turn.y + turn.z * turn.z), Math.abs(turn.w));
	}

	@Test
	void itSinksWhenItIsToldToTurnBackWhileItClimbs() {
		for (int told = (int) PodLaunch.LIFT + 2; told <= PodLaunch.CLEAR; told++) {
			float turned = told - 1f, was = PodFlight.above(told + 1f).m31(), climbs = was - PodFlight.above(told).m31(), way = PodFlight.above(turned).m31();
			float ticks = Math.clamp(turned - PodLaunch.LIFT, 1f, 12f), speed = climbs, y = was;
			for (int s = 1; s <= turned; s++) {
				float now = PodFlight.above(turned - s).m31() + PodFlight.slip(s, was - way, climbs - PodFlight.above(turned - 1f).m31() + way, ticks);
				assertTrue(now >= PodFlight.above(turned - s).m31() - 0.05f, "through its ramp, told at " + told);
				assertTrue(Math.abs(now - y - speed) < 1f, "told at " + told + ", after " + s + ": " + speed + " then " + (now - y));
				speed = now - y;
				y = now;
			}
			assertEquals(PodFlight.above(0f).m31(), y, 1e-4f);
		}
	}

	/** They run and turn while it comes: the path bends to where they are, with no jump, whichever way round they have turned. */
	@Test
	void itFollowsWhoeverMoves() {
		for (Owner owner : owners()) for (float turns : new float[]{-15f, 15f}) {
			if (owner.falls) continue; // it comes from the sky then
			int crossing = owner.crossing();
			PodFlight.Winding winding = new PodFlight.Winding();
			PodHeading heading = new PodHeading(owner.yaw);
			Matrix4f before = null;
			Vector3f speed = null;
			for (int t = 0; t <= PodLaunch.CLEAR + crossing; t++) {
				float yaw = owner.yaw + turns * Math.min(t, 50);
				if (t > 0) heading.tick(yaw, 0f);
				Owner now = new Owner(owner.x + 0.28f * t, owner.y, owner.z, yaw, owner.falls, (float) Math.toRadians(-heading.behind(yaw, 1f)), owner.pace);
				Matrix4f pod = PodFlight.to(t, crossing, now.body(), now.load(), owner.pace, winding);
				if (before != null) {
					Vector3f goes = middle(pod).sub(middle(before));
					if (speed != null) assertTrue(goes.distance(speed) < 3f, owner + " at " + t + ": " + speed + " then " + goes);
					assertTrue(turned(before, pod) < 1.2f, owner + " at " + t + ": turned by " + turned(before, pod));
					speed = goes;
				}
				before = pod;
			}
		}
	}

	/** They step into the void anywhere on its way: it goes on from there as fast, dives after them and is behind them for the arrival, in time. */
	@Test
	void itDivesAfterWhoeverFalls() {
		int dives = 0;
		for (Owner owner : owners()) for (double height : new double[]{40, 70, 140}) {
			if (owner.falls || owner.turn != 0f) continue;
			int crossing = owner.crossing();
			for (int at = PodLaunch.LIFT + 1; at < CLEAR + crossing; at += 5) {
				PodFlight.Moving from = PodFlight.Moving.between(owner.at(at - 1f), owner.at(at));
				int takes = PodFlight.dive(from, new Owner(owner.x, owner.y, owner.z, owner.yaw, true, 0f, 1f).body(), ticks -> PodFall.blocks(ticks, 0, 0.08), PodFall.spare(height, 0, 0.08));
				if (takes == 0) {
					assertTrue(height < 140, owner + " at " + at + ": time enough from that high");
					continue;
				}
				dives++;
				double fallen = PodFall.blocks(takes, 0, 0.08);
				float left = PodFall.pace(height - fallen, -PodFall.blocks(takes, 0, 0.08) + PodFall.blocks(takes + 1, 0, 0.08), 0.08);
				assertTrue(left > 0f, "the arrival still has the time it needs, from " + height + ": " + fallen + " fallen in " + takes);
				PodFlight.Winding winding = new PodFlight.Winding();
				Vector3f before = middle(from.pod()), speed = from.speed();
				Matrix4f was = from.pod();
				for (int t = 1; t <= takes; t++) {
					Owner now = new Owner(owner.x, owner.y - (float) PodFall.blocks(t, 0, 0.08), owner.z, owner.yaw, true, 0f, 1f);
					Matrix4f pod = PodFlight.dives(t, takes, from, now.body(), 0f, winding);
					Vector3f goes = middle(pod).sub(before);
					String when = owner + " told at " + at + ", " + height + " high, after " + t + " of " + takes + ": " + speed + " then " + goes;
					assertTrue(goes.length() < 10f && goes.distance(speed) < 3.5f, when);
					assertTrue(turned(was, pod) < 1.3f, when + ", turned by " + turned(was, pod));
					if (t == takes) assertTrue(pod.equals(PodRig.place(Shell.HULL, 0f, now.body(), now.load()), 1e-3f), "above their back");
					before = middle(pod);
					speed = goes;
					was = pod;
				}
			}
		}
		assertTrue(dives > 100, dives + " of them");
	}

	@Test
	void theyLieInTheirFall() {
		assertTrue(PodFlight.falling(70f).equals(new Owner(0f, 0f, 0f, 70f, true, 0f, 1f).body(), 1e-4f));
	}

	/** The last of the flight is the first frame of the arrival: at the same place, turned the same way, at the same speed. */
	@Test
	void itBecomesTheArrival() {
		for (Owner owner : owners()) {
			int crossing = owner.crossing();
			assertTrue(crossing > 0, owner + " is close enough");
			float end = CLEAR + crossing, h = 0.02f;
			Matrix4f first = PodRig.place(Shell.HULL, 0f, owner.body(), owner.load()), last = owner.at(end - 1e-4f);
			assertEquals(0f, middle(first).distance(middle(last)), 0.002f, owner + ": the same place");
			assertEquals(0f, turned(first, last), 0.002f, owner + ": turned the same way");
			assertEquals(first.getScale(new Vector3f()).x, last.getScale(new Vector3f()).x, 1e-5f);
			assertTrue(PodRig.place(Shell.HULL, h * owner.pace, owner.body(), owner.load()).equals(owner.at(end + h), 1e-4f), owner + ": then it is the arrival itself");
			Vector3f before = middle(owner.at(end - 1e-4f)).sub(middle(owner.at(end - h))).div(h), after = middle(owner.at(end + h)).sub(middle(owner.at(end))).div(h);
			assertEquals(0f, before.distance(after), 0.06f * after.length(), owner + ": as fast, " + before + " then " + after);
			assertEquals(turned(owner.at(end), owner.at(end + h)) / h, turned(owner.at(end - h), owner.at(end - 1e-4f)) / h, 0.05f * owner.pace, owner + ": turning as fast");
		}
	}

	/** From its ramp to the arrival there is no jump, neither where it is nor how it is turned; what comes then is checked above, and in PodSequenceTest. */
	@Test
	void nothingJumps() {
		for (Owner owner : owners()) smooth(owner.toString(), owner::at, CLEAR + owner.crossing());
		for (float angle = 0f; angle < 6f; angle += 0.7f) {
			float x = 300f * (float) Math.cos(angle), z = 300f * (float) Math.sin(angle);
			smooth("away " + angle, t -> PodFlight.away(t, x, z), PodFlight.AWAY);
		}
	}

	private static void smooth(String who, Function<Float, Matrix4f> path, float end) {
		float step = 0.1f;
		Vector3f speed = new Vector3f();
		Matrix4f before = path.apply(0f);
		for (float t = step; t <= end; t += step) {
			Matrix4f now = path.apply(t);
			Vector3f goes = middle(now).sub(middle(before)).div(step);
			assertTrue(goes.distance(speed) < 0.22f, who + " at " + t + ": " + speed + " then " + goes);
			assertTrue(turned(before, now) < 0.2f, who + " at " + t + " turns by " + turned(before, now));
			speed = goes;
			before = now;
		}
	}

	/** Whoever is on the same ground: it never dives into it on its way. */
	@Test
	void itStaysOverTheGround() {
		for (Owner owner : owners()) {
			if (owner.y != 0f) continue;
			for (float t = CLEAR; t < CLEAR + owner.crossing(); t += 0.25f) {
				Matrix4f pod = owner.at(t);
				for (float y : new float[]{-13f, 29.5f}) for (int side = 0; side < 4; side++) {
					Vector3f corner = pod.transformPosition(new Vector3f(side % 2 == 0 ? 10f : -10f, y, side < 2 ? 10f : -10f));
					assertTrue(corner.y > 1f, owner + " at " + t + ": " + corner);
				}
			}
		}
	}

	@Test
	void itStandsOnItsRampAndRisesStraightUp() {
		Matrix4f rest = PodRamp.pod();
		assertTrue(rest.equals(PodFlight.above(0f), 1e-6f));
		assertEquals(6f / 16f, rest.transformPosition(new Vector3f(0f, 29.5f, 0f)).y, 1e-5f, "its jets are off the grid");
		assertTrue(rest.transformPosition(new Vector3f(0f, -13f, 0f)).y < 3f, "it takes no more than three blocks");
		assertTrue(rest.transformDirection(new Vector3f(0f, 0f, -1f)).z < 0f, "its doors are to the front");
		for (Owner owner : owners()) for (float t = 0f; t <= CLEAR; t += 0.5f) {
			Vector3f at = middle(owner.at(t));
			assertEquals(0f, Math.abs(at.x) + Math.abs(at.z), 1e-5f);
			assertEquals(0f, turned(rest, owner.at(t)), 1e-3f);
		}
	}

	@Test
	void beyondThatItIsLostInTheSky() {
		assertEquals(0, new Owner(0, 0, -200, 0, false, 0f, 1f).crossing());
		Matrix4f last = PodFlight.away(PodFlight.AWAY, 0f, -200f), before = PodFlight.away(PodFlight.AWAY - 0.1f, 0f, -200f);
		Vector3f goes = middle(last).sub(middle(before)).normalize(), nose = last.transformDirection(new Vector3f(0f, -1f, 0f)).normalize();
		assertTrue(middle(last).y > 90f && middle(last).z < -5f, "high, and that way: " + middle(last));
		assertTrue(goes.dot(nose) > 0.99f, "its nose where it goes");
	}

	/** The pod alone is drawn as that of the arrival at its first moment, wherever it is. */
	@Test
	void aroundAnybodyItIsTheSamePod() {
		Matrix4f hull = PodFlight.above(20f);
		assertTrue(hull.equals(PodRig.place(Shell.HULL, 0f, PodFlight.around(hull), Load.WHOLE), 1e-4f));
	}

	// ------------------------------------------------------------------------------------------------ home, and out to take a suit back

	/** The four ways, each with what the arrival does at its end over there. */
	private record Way(String name, int crossing, Function<Float, Matrix4f> path, Matrix4f there, Vector3f speed) {
	}

	private static List<Way> ways(Owner owner) {
		List<Way> all = new ArrayList<>();
		float h = 0.05f, gone = PodSequence.GONE;
		Matrix4f begins = PodRig.place(Shell.HULL, 0f, owner.body(), owner.load()), over = PodRig.place(Shell.HULL, gone, owner.body(), owner.load());
		Vector3f comes = middle(PodRig.place(Shell.HULL, h, owner.body(), owner.load())).sub(middle(begins)).div(h), leaves = middle(over).sub(middle(PodRig.place(Shell.HULL, gone - h, owner.body(), owner.load()))).div(h);
		PodFlight.Moving stored = PodFlight.stored(owner.body(), owner.load()), left = PodFlight.left(owner.body(), owner.load()), down = PodFlight.comes(owner.body(), owner.load());
		int a = PodFlight.crossing(stored), b = PodFlight.crossing(left), c = PodFlight.crossing(down);
		all.add(new Way("home with the suit", a, t -> PodFlight.home(CLEAR + a - t, a, stored), begins, comes.negate(new Vector3f())));
		all.add(new Way("home without it", b, t -> PodFlight.home(CLEAR + b - t, b, left), over, leaves));
		// Backwards in time, to be looked at from its owner as well.
		all.add(new Way("out to take it back", c, t -> PodFlight.fetch(CLEAR + c - t, c, down), over, leaves));
		return all;
	}

	/** It is where the arrival has left it, goes on as fast, and there is no jump until it is on its ramp. */
	@Test
	void itGoesHomeFromWhereItIs() {
		for (Owner owner : owners()) for (Way way : ways(owner)) {
			String who = way.name + ", " + owner;
			assertTrue(way.crossing > 0, who);
			assertTrue(way.path.apply(0f).equals(way.there, 2e-3f), who + ": the same place\n" + way.there + way.path.apply(0f));
			float h = 0.02f;
			Vector3f goes = middle(way.path.apply(h)).sub(middle(way.path.apply(0f))).div(h);
			assertEquals(0f, goes.distance(way.speed), 0.1f * way.speed.length(), who + ": as fast, " + way.speed + " then " + goes);
			assertTrue(way.path.apply(way.crossing + CLEAR).equals(PodRamp.pod(), 1e-5f), who + ": on its ramp");
			Vector3f before = middle(way.path.apply(way.crossing - h)), at = middle(way.path.apply((float) way.crossing)), after = middle(way.path.apply(way.crossing + h));
			assertEquals(0f, at.sub(before, new Vector3f()).distance(after.sub(at)) / h, 0.1f, who + ": straight down over it");
			Vector3f speed = new Vector3f(way.speed);
			Matrix4f last = way.path.apply(0f);
			for (float t = 0.1f; t <= way.crossing + CLEAR; t += 0.1f) {
				Matrix4f now = way.path.apply(t);
				Vector3f moves = middle(now).sub(middle(last)).div(0.1f);
				assertTrue(moves.distance(speed) < 0.22f, who + " at " + t + ": " + speed + " then " + moves);
				assertTrue(turned(last, now) < 0.08f, who + " at " + t + " turns by " + turned(last, now));
				speed = moves;
				last = now;
			}
		}
	}

	/** On its way it flies nose first; over its ramp its jets are under it. */
	@Test
	void itCrossesNoseFirst() {
		for (Owner owner : owners()) for (Way way : ways(owner)) {
			float t = way.crossing * 0.5f;
			Vector3f goes = middle(way.path.apply(t + 0.1f)).sub(middle(way.path.apply(t))).normalize(), nose = way.path.apply(t).transformDirection(new Vector3f(0f, -1f, 0f)).normalize();
			boolean out = way.name.startsWith("out");
			if (middle(way.there).distance(middle(PodFlight.above(CLEAR))) > 25f) assertTrue((out ? -1 : 1) * goes.dot(nose) > 0.8f, way.name + ", " + owner + ": " + goes + " with its nose to " + nose);
		}
	}
}
