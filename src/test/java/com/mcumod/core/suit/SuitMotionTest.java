package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.suit.SuitMotion.Frame;
import com.mcumod.core.suit.SuitMotion.Plan;
import java.util.List;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Looks at every path much more often than any screen does: nothing jumps, nothing starts or stops at once. */
class SuitMotionTest {

	private static final float STEP = 1 / 50f;
	private static final Vec3 HERE = new Vec3(100.5, 64, -20.5), THERE = new Vec3(112, 66, -3), SKY = HERE.add(26, 40, 9);

	private static final List<Plan> PLANS = List.of(
			Plan.rise(true, HERE, THERE, 170, Vec3.ZERO, SuitMotion.HOLDERS), Plan.rise(true, HERE, HERE, 0, Vec3.ZERO, 0), Plan.rise(false, HERE, THERE, -90, new Vec3(1, 0.5, 0), 12),
			Plan.descend(SKY, HERE, 40, -170), Plan.descend(HERE.add(0, 6, 0), HERE, 10, 10), Plan.descend(THERE, HERE, 0, 90),
			Plan.glide(HERE, THERE, 0, 120, new Vec3(-1, 0.4, 0), new Vec3(0, 0, 1), 4, SuitMotion.crossing(20)), Plan.glide(HERE, HERE, 0, 0, new Vec3(2, 0.4, 0), new Vec3(1, 0, 0), 0, SuitMotion.crossing(0)));

	/** An eased half turn within 13 ticks is 21 degrees a tick at its fastest: twice that when one ends as the next begins. A jump would be thousands. */
	private static final double HALF_TURN = 180 * 1.5 / 13, TILT = 25;

	private static double tilt(Frame a, Frame b) {
		return Math.abs(b.lean() - a.lean()) + Math.abs(b.roll() - a.roll());
	}

	private static double turn(Frame a, Frame b) {
		return Math.abs(Mth.wrapDegrees(b.yaw() - a.yaw())) + Math.abs(b.lean() - a.lean()) + Math.abs(b.roll() - a.roll());
	}

	private static double pose(Frame a, Frame b) {
		return Math.abs(b.air() - a.air()) + Math.abs(b.crouch() - a.crouch()) + Math.abs(b.kick() - a.kick()) + Math.abs(b.open() - a.open()) + Math.abs(b.thrust() - a.thrust());
	}

	/** Blocks and degrees a tick, and how much of either may come within a tick. */
	private static void smooth(String what, Function<Float, Frame> path, float from, float to, double speed, double pull, double turn) {
		Frame before = path.apply(from);
		Vec3 last = null;
		for (float t = from + STEP; t <= to; t += STEP) {
			Frame now = path.apply(t);
			Vec3 moved = now.at().subtract(before.at()).scale(1 / STEP);
			assertTrue(moved.length() < speed, what + " goes " + moved.length() + " blocks a tick at " + t);
			// Feet that touch the ground stop at once, but slowly.
			if (last != null) assertTrue(moved.subtract(last).length() < 0.06 || moved.subtract(last).length() / STEP < pull, what + " is pulled by " + moved.subtract(last).length() / STEP + " at " + t);
			double yaw = Math.abs(Mth.wrapDegrees(now.yaw() - before.yaw())) / STEP, tilt = tilt(before, now) / STEP;
			assertTrue(yaw < turn, what + " turns " + yaw + " degrees a tick at " + t);
			assertTrue(tilt < TILT, what + " tilts " + tilt + " degrees a tick at " + t);
			assertTrue(pose(before, now) / STEP < 1.2, what + " changes its pose by " + pose(before, now) / STEP + " a tick at " + t);
			last = moved;
			before = now;
		}
	}

	@Test
	void nothingJumps() {
		for (Plan plan : PLANS) smooth(plan.kind() + " of " + (plan.whole() ? "a suit" : "a part"), plan::at, 0, plan.end() - 2 * STEP, 3.2, 0.45, 1.5 * HALF_TURN); // a part locks with a click
	}

	@Test
	void itLeavesAsItStood() {
		for (Plan plan : PLANS) {
			if (plan.kind() == SuitMotion.Kind.DESCEND) continue;
			assertEquals(Frame.still(HERE, plan.yaw()), plan.at(0));
			assertEquals(Frame.still(HERE, plan.yaw()), plan.at(plan.rest()));
			assertTrue(plan.speed(plan.rest()).length() < 0.02);
		}
	}

	@Test
	void itStandsBeforeAnythingTakesOver() {
		for (Plan plan : PLANS) {
			if (plan.kind() == SuitMotion.Kind.RISE) continue;
			for (float early = plan.whole() ? SuitMotion.STILL : 0; early >= -5; early -= 0.5f) {
				Frame end = plan.at(plan.end() - early);
				assertEquals(0, end.at().distanceTo(plan.to()), 1.0E-6);
				assertEquals(0, Mth.wrapDegrees(end.yaw() - plan.turned()), 1.0E-3);
				assertEquals(0, pose(end, Frame.still(HERE, 0)) - (plan.whole() ? 0 : end.thrust()), 1.0E-5);
				assertEquals(0, Math.abs(end.lean()) + Math.abs(end.roll()), 1.0E-4);
			}
		}
	}

	/** The end of a tick is the beginning of the next one. */
	@Test
	void aTickEndsWhereTheNextBegins() {
		for (Plan plan : PLANS) for (int t = 0; t < plan.end(); t++) assertEquals(plan.at(t + 1f), plan.at((t + 1) + 0f));
	}

	@Test
	void itBendsItsKneesThenRises() {
		Plan plan = PLANS.getFirst();
		assertTrue(plan.at(plan.rest() + 5).crouch() > 0.9 && plan.at(plan.rest() + 5).at().equals(HERE));
		assertTrue(plan.at(plan.rest() + 30).at().y > HERE.y + 15 && plan.at(plan.rest() + 30).lean() > 45);
	}

	@Test
	void itBrakesWithItsLegsForward() {
		Plan plan = PLANS.get(3);
		assertTrue(plan.at(SuitMotion.APPROACH * 0.15f).lean() > 40, "leans into it");
		Frame braking = plan.at(SuitMotion.APPROACH * 0.72f);
		assertTrue(braking.lean() < -15 && braking.kick() > 0.3 && braking.open() > 0.6 && braking.thrust() > 0.9, "brakes: " + braking);
		assertTrue(plan.at(SuitMotion.APPROACH + 5).crouch() > 0.9 && plan.at(SuitMotion.APPROACH + 5).thrust() == 0, "lands on its knees");
	}

	/** Called back on its way up, sent back on its way down: from any moment of any path to any other. */
	@Test
	void aNewPathGoesOnFromTheOldOne() {
		for (Plan old : PLANS) for (float when : new float[]{3.3f, 15.7f, 24.2f, 38.5f}) {
			Frame seen = old.at(when);
			Vec3 speed = old.speed(when);
			for (Plan next : List.of(Plan.descend(seen.at(), THERE, seen.yaw(), 30), Plan.rise(true, seen.at(), THERE, seen.yaw(), Vec3.ZERO, -SuitMotion.CROUCH), Plan.glide(seen.at(), THERE, seen.yaw(), 0, speed.scale(4), new Vec3(0, 1, 0), 0, 40))) {
				Function<Float, Frame> path = t -> SuitMotion.join(seen, speed, next.at(0), next.speed(0), next.at(t), t);
				assertEquals(0, path.apply(0f).at().distanceTo(seen.at()), 1.0E-6);
				assertEquals(0, pose(path.apply(0f), seen) + turn(path.apply(0f), seen), 1.0E-3);
				Vec3 first = path.apply(0.02f).at().subtract(path.apply(0f).at()).scale(50);
				assertEquals(0, first.distanceTo(speed), 0.1, old.kind() + " then " + next.kind() + " at " + when);
				smooth(old.kind() + " then " + next.kind(), path, 0, next.end() - 2 * STEP, 6, 1.2, 2.5 * HALF_TURN);
			}
		}
	}
}
