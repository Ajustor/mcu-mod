package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.octopus.GripPlanner.Probe;
import com.mcumod.phases.octopus.GripPlanner.Spot;
import com.mcumod.phases.octopus.LiftMotion.Wish;
import com.mcumod.phases.octopus.LiftRules.Support;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;

/** Carried by the arms: as high as one has learnt, never without a hold, and never with a jolt. */
class LiftTest {

	private static final double PIT = Double.NEGATIVE_INFINITY;
	private static final Wish NOTHING = new Wish(false, false, false, false, false), UP = new Wish(true, false, false, false, false),
			DOWN = new Wish(false, true, false, false, false), LAND = new Wish(false, false, true, false, false);

	/** Ground of any height, of which a line sees the top, or a side. */
	private static Probe ground(DoubleBinaryOperator height) {
		return (x0, y0, z0, x1, y1, z1) -> {
			if (y0 < height.applyAsDouble(x0, z0)) return null; // from inside
			for (int i = 1; i <= 400; i++) {
				double t = i / 400.0, x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t, z = z0 + (z1 - z0) * t, h = height.applyAsDouble(x, z);
				if (y > h) continue;
				boolean falls = x0 == x1 && z0 == z1;
				return falls ? new Spot(x, h, z, 0, 1, 0) : new Spot(x, y, z, x0 > x1 ? 1 : x0 < x1 ? -1 : 0, 0, x0 == x1 ? (z0 > z1 ? 1 : -1) : 0);
			}
			return null;
		};
	}

	/** Somebody who is carried there, and the server that watches them. */
	private static final class Body {
		final LiftMotion motion = new LiftMotion();
		final LiftCheck check = new LiftCheck();
		final Probe world;
		final double highest;
		double x, y, z, speed, jolt;
		boolean fine = true;

		Body(DoubleBinaryOperator ground, double highest, double y) {
			world = ground(ground);
			this.highest = highest;
			this.y = y;
		}

		void go(int ticks, double pace, Wish wish) {
			for (int i = 0; i < ticks; i++) {
				double before = speed;
				speed = motion.step(y, speed, LiftRules.around(x, y, z, 1, highest, pace, 0, true, world), highest, wish);
				jolt = Math.max(jolt, Math.abs(speed - before));
				x += pace;
				y += speed;
				fine &= check.tick(x, y, z, LiftRules.around(x, y, z, 1, highest, 0, 0, true, world), highest);
			}
		}
	}

	@Test
	void fourBlocksThenEightTwelveAndSixteen() {
		int[] heights = {4, 8, 12, 16};
		for (int rank = 0; rank <= 3; rank++) {
			assertEquals(heights[rank], LiftRules.highest(rank));
			Body body = new Body((x, z) -> 0, LiftRules.highest(rank), 0);
			body.go(40, 0, NOTHING);
			assertEquals(LiftMotion.STARTS, body.y, 0.05, "they stand up");
			body.go(160, 0, UP);
			assertEquals(heights[rank], body.y, 0.05);
			body.go(60, 0.22, NOTHING);
			assertEquals(heights[rank], body.y, 0.05, "and walk there");
			body.go(160, 0, DOWN);
			assertEquals(LiftRules.LOWEST, body.y, 0.05);
			assertTrue(body.fine, "the server has nothing to say");
			assertTrue(body.jolt <= 0.0501, "jolt of " + body.jolt);
		}
		assertEquals(16, LiftRules.highest(9));
		assertEquals(OctopusArms.HIGHEST, LiftRules.highest(LiftRules.RANKS));
	}

	@Test
	void letGoOfTheKeyTheyStopThere() {
		Body body = new Body((x, z) -> 0, 16, 0);
		body.go(30, 0, NOTHING);
		body.go(30, 0, UP);
		double at = body.y;
		body.go(40, 0, NOTHING);
		assertTrue(body.y - at < 1.7 && body.y >= at - 0.05, "from " + at + " to " + body.y);
	}

	@Test
	void overAWallAHoleAndAStream() {
		// A wall of three blocks, one thick; then a hole as deep as one likes, three wide.
		Body body = new Body((x, z) -> x > 10 && x < 11 ? 3 : x > 20 && x < 23 ? PIT : 0, 4, 0);
		body.go(40, 0, NOTHING);
		body.go(60, 0, UP);
		double lowest = 9, highest = 0;
		for (int i = 0; i < 150; i++) {
			body.go(1, 0.21, NOTHING);
			lowest = Math.min(lowest, body.y);
			highest = Math.max(highest, body.y);
			if (body.x > 9.7 && body.x < 11.3) assertTrue(body.y > 3, "through the wall at " + body.x + ", " + body.y);
		}
		assertTrue(body.x > 30 && lowest > 3 && highest < 6, "between " + lowest + " and " + highest);
		assertTrue(body.fine && body.jolt < 0.06, "jolt of " + body.jolt);
	}

	@Test
	void lowBeforeAWallTheyRiseInTime() {
		Body body = new Body((x, z) -> x > 10 && x < 12 ? 2 : 0, 4, 0);
		body.go(40, 0, NOTHING);
		for (int i = 0; i < 80; i++) {
			body.go(1, 0.21, NOTHING);
			if (body.x > 9.7 && body.x < 12.3) assertTrue(body.y > 1.95, "feet at " + body.y + " over a wall of two");
		}
		body.go(60, 0, NOTHING);
		assertEquals(LiftMotion.STARTS, body.y, 0.1, "as high as before, once it is behind them");
	}

	@Test
	void overTheEdgeTheyComeDownGently() {
		Body body = new Body((x, z) -> x > 5 ? -60 : 0, 4, 0);
		body.go(100, 0, UP);
		body.go(60, 0.22, NOTHING);
		assertTrue(body.x > 12 && body.y < 4, "no hold out there");
		double before = body.y;
		body.go(100, 0, UP);
		assertEquals(-15, body.y - before, 1.2, "jump as one may, they sink");
		assertTrue(body.fine);
		body.go(500, 0, NOTHING);
		assertTrue(body.y > -56.5 && body.y < -55, "down there they stand again, at " + body.y);
	}

	@Test
	void aWallTakesThemHigher() {
		Body body = new Body((x, z) -> x > 2 ? 30 : 0, 4, 0);
		body.go(300, 0, UP);
		assertTrue(body.y > 12 && body.motion.climbs(), "at " + body.y);
		assertTrue(body.fine);
		double at = body.y;
		body.go(60, 0, NOTHING);
		assertEquals(at, body.y, 0.6, "and holds them");
		body.go(200, 0, DOWN);
		assertTrue(body.y < 4.1 && !body.motion.climbs(), "back on the ground, at " + body.y);
	}

	@Test
	void upACliffAndOntoIt() {
		DoubleBinaryOperator cliff = (x, z) -> x > 3 ? 25 : 0;
		Body body = new Body(cliff, 4, 0);
		body.go(40, 0, NOTHING);
		for (int i = 0; i < 300 && body.x < 5.5; i++) {
			boolean stopped = body.y < cliff.applyAsDouble(body.x + 0.3 + 0.21, 0); // what the game does to whoever walks into a wall
			body.go(1, stopped ? 0 : 0.21, new Wish(true, false, false, stopped, false));
		}
		assertTrue(body.x > 5 && body.y > 26.5, "at " + body.x + ", " + body.y);
		body.go(60, 0, UP);
		assertEquals(29, body.y, 0.05, "as high over that ground as over any other");
		body.go(60, 0, DOWN);
		assertEquals(25 + LiftRules.LOWEST, body.y, 0.05);
		assertTrue(body.fine && body.jolt < 0.06, "jolt of " + body.jolt);
	}

	@Test
	void putDownItNeverHurts() {
		Body body = new Body((x, z) -> 0, 16, 0);
		body.go(250, 0, UP);
		double fastest = 0;
		for (int i = 0; i < 200 && body.y > 0; i++) {
			body.go(1, 0, LAND);
			fastest = Math.min(fastest, body.speed);
		}
		assertTrue(body.y <= 0 && fastest > -0.26, "at " + body.y + ", " + fastest);
		assertTrue(body.fine);
	}

	@Test
	void outOfAFallTheyAreCaught() {
		Body body = new Body((x, z) -> 0, 8, 7);
		body.speed = -1;
		double lowest = 9;
		for (int i = 0; i < 60; i++) {
			body.go(1, 0, NOTHING);
			lowest = Math.min(lowest, body.y);
		}
		assertTrue(lowest > 0.5, "down to " + lowest);
		assertTrue(body.fine);
	}

	@Test
	void theArmsAreLongerOnlyForAWallFurtherAway() {
		assertEquals(ArmChain.LENGTH, GripPlanner.holding(0), "told to hold without more, they are as they always were");
		assertTrue(GripPlanner.holding(LiftRules.WALL) > ArmChain.LENGTH && GripPlanner.holding(LiftRules.WALL) < ArmChain.LONGEST);
	}

	@Test
	void whatTheClawsFind() {
		Support flat = LiftRules.around(0, 3, 0, 1, 4, 0, 0, true, ground((x, z) -> 0));
		assertTrue(flat.stands() && !flat.wall());
		assertEquals(4, flat.limit(4), 1.0E-6);
		assertFalse(LiftRules.around(0, 6, 0, 1, 4, 0, 0, true, ground((x, z) -> 0)).stands(), "too far down");
		assertFalse(LiftRules.around(0, 3, 0, 1, 4, 0, 0, true, ground((x, z) -> Math.abs(x) < 0.2 && Math.abs(z) < 0.2 ? 0 : PIT)).stands(), "one claw on a pole does not carry anybody");
		assertTrue(LiftRules.around(0, 3, 0, 1, 4, 0, 0, true, ground((x, z) -> x > 3 ? 20 : PIT)).wall());
		assertFalse(LiftRules.around(0, 3, 0, 1, 4, 0, 0, true, ground((x, z) -> x > 3.7 ? 20 : PIT)).wall());
		assertTrue(LiftRules.around(0, 3, 0, 1, 4, 0, 0, true, (x0, y0, z0, x1, y1, z1) -> y1 > y0 ? new Spot(x0, y1, z0, 0, -1, 0) : null).wall(), "a ceiling");
		assertFalse(Support.NOTHING.isAny());
	}

	@Test
	void nobodyFliesWithThem() {
		LiftCheck check = new LiftCheck();
		int t = 0;
		while (t < 200 && check.tick(0, 80, 0, Support.NOTHING, 4)) t++;
		assertTrue(t > 20 && t < 60, "still in the air after " + t);
		check.forget();
		Support flat = LiftRules.around(0, 3, 0, 1, 4, 0, 0, true, ground((x, z) -> 0));
		for (t = 0; t < 200 && check.tick(t * 0.8, 3, 0, flat, 4); t++) ;
		assertTrue(t < 25, "faster than any claw for " + t);
		check.forget();
		for (t = 0; t < 200 && check.tick(0, 3 + t * 0.6, 0, new Support(false, 0, 0, PIT, true), 4); t++) ;
		assertTrue(t < 25, "up a wall for " + t);
		check.forget();
		for (t = 0; t < 400; t++) assertTrue(check.tick(t * 0.29, 3, 0, flat, 4), "one who sprints does nothing wrong");
		assertTrue(check.tick(500, 90, 0, flat, 4), "sent elsewhere is not running");
	}

	@Test
	void theHigherTheDearer() {
		assertEquals(100 / 20f, ArmsCost.carried(0), 1.0E-4);
		assertEquals(200 / 20f, ArmsCost.carried(4), 1.0E-4);
		assertEquals(500 / 20f, ArmsCost.carried(16), 1.0E-4);
		assertTrue(OctopusCharge.CAPACITY / ArmsCost.carried(16) / 20 > 180, "more than three minutes at the very top");
		assertEquals(120, ArmsCost.of(100, 0, true), 1.0E-3);
		assertEquals(64, ArmsCost.of(100, 0.36f, false), 1.0E-3);
		assertEquals(25, ArmsCost.of(100, 2, false), 1.0E-3);
	}
}
