package com.mcumod.phases.falcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase1.ability.HoverFlight;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GlideRulesTest {

	private static final Vec3 AHEAD = new Vec3(0, 0, 1);

	private static Vec3 fly(Vec3 speed, Vec3 look, boolean push, int ticks) {
		for (int i = 0; i < ticks; i++) speed = GlideRules.step(speed, look, push, false, false);
		return speed;
	}

	@Test
	void engines_are_faster_than_a_suit_that_sprints_and_slower_than_one_that_is_pushed() {
		double pace = fly(AHEAD.scale(0.5), AHEAD, true, 100).length();
		assertEquals(GlideRules.PUSHED, pace, 0.02);
		assertTrue(pace > HoverFlight.full(0.092f), "the Mark 85 at a sprint");
		assertTrue(GlideRules.FASTEST < 2.7, "the slowest suit pushed goes at 2.72");
	}

	@Test
	void a_dive_is_faster_and_a_climb_slower() {
		double down = fly(AHEAD, new Vec3(0, -1, 0.2).normalize(), true, 100).length(), up = fly(AHEAD, new Vec3(0, 1, 0.2).normalize(), true, 100).length();
		assertTrue(down > GlideRules.PUSHED + 0.4 && down <= GlideRules.FASTEST + 1e-6, "" + down);
		assertTrue(up > 1.3 && up < 1.8, "" + up);
	}

	@Test
	void without_engines_one_always_comes_down_but_far_away() {
		Vec3 at = Vec3.ZERO, speed = AHEAD.scale(1.5);
		for (int i = 0; i < 1200 && at.y > -60; i++) {
			speed = GlideRules.step(speed, AHEAD, false, false, false);
			at = at.add(speed);
		}
		assertTrue(at.y <= -60, "it never came down: " + at);
		assertTrue(at.z > 180 && at.z < 900, "" + at);
	}

	@Test
	void pumping_up_and_down_does_not_climb() {
		Vec3 at = Vec3.ZERO, speed = AHEAD.scale(1.5);
		double highest = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < 2000; i++) {
			speed = GlideRules.step(speed, new Vec3(0, i / 40 % 2 == 0 ? -0.6 : 0.6, 0.8), false, false, false);
			at = at.add(speed);
			if (i > 1000) highest = Math.max(highest, at.y);
		}
		assertTrue(highest < 0, "" + highest);
	}

	@Test
	void they_open_with_a_leap_wherever_one_looks() {
		for (Vec3 look : new Vec3[]{AHEAD, new Vec3(0, -0.5, 0.87), new Vec3(0, 0.7, 0.7)}) {
			Vec3 speed = GlideRules.leap(Vec3.ZERO, look);
			double y = speed.y;
			for (int i = 0; i < GlideRules.RISES; i++) {
				speed = GlideRules.step(speed, GlideRules.rising(look), true, false, false);
				y += speed.y;
			}
			assertTrue(y > 5 && y < 12, look + ": " + y);
		}
	}

	@Test
	void nobody_stays_where_they_are() {
		Vec3 speed = AHEAD;
		double y = 0;
		for (int i = 0; i < 60; i++) {
			speed = GlideRules.step(speed, AHEAD, false, true, false);
			y += speed.y;
		}
		assertTrue(y < -4, "" + y);
	}

	@Test
	void turns_are_quick_and_quicker_on_a_wing_tip() {
		Vec3 back = AHEAD.scale(-1);
		assertTrue(turned(false, new Vec3(1, 0, 0)) <= 8);
		assertTrue(turned(true, back) <= 3);
		double kept = AHEAD.scale(2).length();
		Vec3 speed = GlideRules.step(AHEAD.scale(2), back, true, true, true);
		assertTrue(speed.length() > kept * 0.95);
	}

	/** Ticks until they go where they look, all but ten degrees. */
	private static int turned(boolean tight, Vec3 look) {
		Vec3 speed = AHEAD.scale(2);
		for (int i = 1; i < 100; i++) {
			speed = GlideRules.step(speed, look, true, tight, tight);
			if (speed.normalize().dot(look) > 0.985) return i;
		}
		return 100;
	}

	@Test
	void the_reserve_lasts_forty_seconds_and_fills_in_ten() {
		float left = 100;
		int ticks = 0;
		while (left > 0) {
			left = GlideRules.reserve(left, true, false, 0);
			ticks++;
		}
		assertEquals(800, ticks);
		assertEquals(left, GlideRules.reserve(left, false, false, 0));
		for (ticks = 0; left < 100; ticks++) left = GlideRules.reserve(left, false, true, 0);
		assertEquals(200, ticks);
	}
}
