package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.SuitCourse.Air;
import com.mcumod.core.suit.SuitCourse.Body;
import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitSwarm.Plan;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SuitSwarmTest {

	private static final float STEP = 0.1f;
	private static final Vec3 FROM = new Vec3(0.5, 1, 0.5), TO = new Vec3(20.5, 1, 4.5), UP = new Vec3(0, 1, 0);
	private static final Air OPEN = (x, y, z) -> y >= 1;
	/** Ground, and a wall with a hole of one block in it. */
	private static final Air WINDOW = (x, y, z) -> y >= 1 && (x != 10 || y == 3 && z == 1);

	private static SuitSwarm swarm(Air air, Vec3 from, Vec3 to, boolean loose, boolean gathers) {
		SuitCourse.Way way = SuitCourse.find(air, Body.PART, from.add(UP).add(0, -0.3, 0), to.add(UP).add(0, -0.3, 0), 9000);
		assertTrue(way.there());
		return new SuitSwarm(SuitSwarm.plan(air, from, 30, from.add(UP), way.points().stream().map(p -> p.add(0, 0.3, 0)).toList(), to, -150, loose, gathers, SuitPart.ALL, Vec3.ZERO));
	}

	/** Every part, much more often than any screen looks. */
	private static void smooth(SuitSwarm swarm) {
		for (SuitPart part : SuitPart.values()) {
			Frame before = swarm.at(part, 0);
			Vec3 last = null;
			for (float t = STEP; t < swarm.end() + 5; t += STEP) {
				Frame now = swarm.at(part, t);
				Vec3 pace = now.at().subtract(before.at()).scale(1 / STEP);
				String when = part + " at " + t + " of " + swarm.end();
				assertTrue(pace.length() < 1.9, when + " goes " + pace.length() + " blocks a tick");
				if (last != null && now.at().distanceTo(swarm.at(part, 999).at()) > 0.03) assertTrue( // it locks with a click
						pace.subtract(last).length() / STEP < 0.5, when + " is pulled by " + pace.subtract(last).length() / STEP);
				assertTrue(Math.abs(Mth.wrapDegrees(now.yaw() - before.yaw())) / STEP < 30, when + " turns by " + (now.yaw() - before.yaw()) / STEP);
				assertTrue((Math.abs(now.lean() - before.lean()) + Math.abs(now.roll() - before.roll())) / STEP < 25, when + " tilts");
				last = pace;
				before = now;
			}
		}
	}

	@Test
	void nothingJumps() {
		for (Air air : List.of(OPEN, WINDOW)) for (boolean loose : new boolean[]{false, true}) for (boolean gathers : new boolean[]{false, true}) smooth(swarm(air, FROM, TO, loose, gathers));
		smooth(new SuitSwarm(SuitSwarm.hover(OPEN, FROM.add(UP), 0, SuitPart.ALL)));
	}

	/** Each part leaves from where it is on the suit, and ends where it is on it. */
	@Test
	void fromASuitToASuit() {
		SuitSwarm swarm = swarm(OPEN, FROM, TO, false, true);
		for (SuitPart part : SuitPart.values()) {
			assertEquals(Frame.still(part.place(FROM, 30, 1.95, 1), 30), swarm.at(part, 0));
			Frame end = swarm.at(part, swarm.end());
			assertEquals(0, end.at().distanceTo(part.place(TO, -150, 1.95, 1)), 0.01, part + " is in its place");
			assertEquals(0, Mth.wrapDegrees(end.yaw() + 150), 0.01);
			assertEquals(0, Math.abs(end.lean()) + Math.abs(end.roll()) + end.air(), 0.01);
		}
		assertEquals(0, swarm.middle(0).distanceTo(FROM), 1.0E-6);
		assertEquals(0, swarm.middle(swarm.end()).distanceTo(TO), 1.0E-6);
		assertEquals(-150, swarm.yaw(swarm.end()));
	}

	/** Nothing goes through the wall but where the hole is. */
	@Test
	void oneAfterTheOtherThroughTheHole() {
		SuitSwarm swarm = swarm(WINDOW, FROM, TO, false, true);
		for (SuitPart part : SuitPart.values()) {
			for (float t = 0; t <= swarm.end(); t += STEP) {
				Vec3 at = swarm.at(part, t).at();
				if (at.x < 10 || at.x > 11) continue;
				assertTrue(at.y > 3.15 && at.y < 3.85 && at.z > 1.15 && at.z < 1.85, part + " goes through the wall at " + at);
			}
		}
	}

	/** In the open they spread out, and never all go the same way. */
	@Test
	void eachItsOwnWay() {
		SuitSwarm swarm = swarm(OPEN, FROM.add(0, 6, 0), TO.add(0, 6, 0), false, true);
		float half = swarm.end() / 2f;
		double widest = 0;
		for (SuitPart a : SuitPart.values()) for (SuitPart b : SuitPart.values()) if (a != b) {
			double apart = swarm.at(a, half).at().distanceTo(swarm.at(b, half).at());
			assertTrue(apart > 0.35, a + " and " + b + " are " + apart + " apart");
			widest = Math.max(widest, apart);
		}
		assertTrue(widest > 3, "they are never more than " + widest + " apart");
	}

	/** What it goes by is little, and says it all. */
	@Test
	void aPartLessIsNotWaitedFor() {
		SuitSwarm all = swarm(OPEN, FROM, TO, false, true);
		Plan plan = all.plan();
		EnumSet<SuitPart> some = EnumSet.of(SuitPart.TORSO, SuitPart.HELMET);
		SuitSwarm few = new SuitSwarm(new Plan(plan.way(), plan.room(), plan.from(), plan.yaw(), plan.to(), plan.turned(), false, true, SuitPart.mask(some), 0));
		assertTrue(few.end() < all.end());
		assertTrue(plan.way().size() < 30, plan.way().size() + " points for 20 blocks");
	}

	/** Told to go elsewhere at any moment, they go on from where they are drawn. */
	@Test
	void anotherWay() {
		Plan first = swarm(OPEN, FROM, TO, false, true).plan();
		for (int turned = 1; turned < 40; turned += 6) {
			for (SuitPart part : SuitPart.values()) {
				SuitSwarm.Sight one = new SuitSwarm.Sight();
				one.follow(first, 0, 0, p -> new SuitSwarm(first).at(p, 0), Vec3.ZERO);
				Vec3 before = one.at(part, turned).at(), pace = before.subtract(one.at(part, turned - STEP).at()).scale(1 / STEP);
				Vec3 middle = new SuitSwarm(first).middle(turned);
				one.follow(SuitSwarm.plan(OPEN, middle, 90, middle, List.of(middle.add(0, 3, -12)), middle.add(0, 0, -20), 0, true, true, SuitPart.ALL, middle.subtract(new SuitSwarm(first).middle(turned - 1))), turned, 0, p -> null, Vec3.ZERO);
				for (float t = turned + STEP; t < turned + 40; t += STEP) {
					Vec3 now = one.at(part, t).at(), next = now.subtract(before).scale(1 / STEP);
					assertTrue(next.length() < 2.5, part + " goes " + next.length() + " at " + (t - turned) + " after " + turned);
					assertTrue(next.subtract(pace).length() / STEP < 0.9, part + " is pulled by " + next.subtract(pace).length() / STEP + " at " + (t - turned) + " after " + turned);
					before = now;
					pace = next;
				}
			}
		}
	}

	/** After somebody who moves on, told so again and again: it does not start from nothing every time. */
	@Test
	void afterSomebody() {
		Vec3 whom = new Vec3(40.5, 1, 0.5), speed = Vec3.ZERO;
		SuitSwarm swarm = swarm(OPEN, FROM, whom, false, true);
		int t = 0;
		for (int all = 0; all < 200; all++, t++) {
			whom = whom.add(0.2, 0, 0);
			Vec3 at = swarm.middle(t);
			if (at.distanceTo(whom) < 12) return;
			if (t < 20) continue;
			speed = at.subtract(swarm.middle(t - 1));
			swarm = new SuitSwarm(SuitSwarm.plan(OPEN, at, swarm.yaw(t), at.add(0, 0.3, 0), List.of(whom.add(UP)), whom, -90, true, true, SuitPart.ALL, speed));
			assertEquals(speed.length(), swarm.middle(1.5f).subtract(swarm.middle(0.5f)).length(), 0.25);
			t = 0;
		}
		throw new AssertionError("still " + swarm.middle(t).distanceTo(whom) + " blocks away");
	}
}
