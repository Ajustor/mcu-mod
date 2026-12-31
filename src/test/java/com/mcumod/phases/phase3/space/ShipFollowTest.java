package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntToDoubleFunction;
import java.util.function.IntUnaryOperator;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShipFollowTest {

	private static final double PACE = 3;

	/** The slowest and the fastest tick of a flight, the furthest from the true place, and how far from it at the end. */
	private record Seen(double slowest, double fastest, double furthest, double last) {
	}

	/** @param where the ship is on the server at each tick; @param told which tick the last word that has come by then is of */
	private static Seen flight(int ticks, int from, IntToDoubleFunction where, IntUnaryOperator told) {
		ShipFollow follow = new ShipFollow();
		double at = where.applyAsDouble(0), slowest = 99, fastest = -99, furthest = 0;
		for (int t = 0; t < ticks; t++) {
			double next = follow.next(new Vec3(0, 0, at), new Vec3(0, 0, where.applyAsDouble(told.applyAsInt(t)))).z;
			if (t >= from) {
				slowest = Math.min(slowest, next - at);
				fastest = Math.max(fastest, next - at);
				furthest = Math.max(furthest, Math.abs(next - where.applyAsDouble(t)));
			}
			at = next;
		}
		return new Seen(slowest, fastest, furthest, Math.abs(at - where.applyAsDouble(ticks)));
	}

	@Test
	void onAGoodLineItKeepsThePace() {
		Seen seen = flight(200, 60, t -> t * PACE, t -> t);
		assertEquals(PACE, seen.slowest(), 0.01);
		assertEquals(PACE, seen.fastest(), 0.01);
		assertEquals(2 * PACE, seen.furthest(), 0.1, "as far behind as the game has everybody be");
	}

	@Test
	void aSilenceIsNotSeen() {
		// Seven ticks without a word, now and then, then all of them at once.
		Seen seen = flight(400, 60, t -> t * PACE, t -> t % 50 < 7 ? t - t % 50 - 1 : t);
		assertTrue(seen.slowest() > PACE * 0.7, "never stops: " + seen);
		assertTrue(seen.fastest() < PACE * 1.5, "never leaps: " + seen);
	}

	@Test
	void aServerThatIsLateIsMadeUpForWithoutALeap() {
		// It does not tick for eight ticks, and does them all in the next one.
		Seen seen = flight(400, 60, t -> (t % 100 < 8 ? t - t % 100 : t) * PACE, t -> t);
		assertTrue(seen.slowest() > PACE * 0.5 && seen.fastest() < PACE * 1.6, seen.toString());
	}

	@Test
	void onArrivingItKeepsThePaceItHad() {
		ShipFollow follow = new ShipFollow();
		follow.startOver(new Vec3(0, 0, PACE));
		// The server holds it where it arrives while the pilot's game changes worlds, then puts it ten blocks further on at once.
		double at = 0;
		for (int t = 0; t < 40; t++) {
			double next = follow.next(new Vec3(0, 0, at), new Vec3(0, 0, t < 4 ? 0 : 10 + (t - 4) * PACE)).z;
			assertTrue(next - at > PACE * 0.6 && next - at < PACE * 1.5, "tick " + t + ": " + (next - at));
			at = next;
		}
	}

	@Test
	void whoeverStopsIsNotOverrunByFar() {
		Seen seen = flight(400, 60, t -> Math.min(t, 100) * PACE, t -> t);
		assertTrue(seen.furthest() < 8 * PACE, "it does not fly away: " + seen);
		assertEquals(0, seen.last(), 0.01, "and comes back to its place");
		assertTrue(seen.slowest() > -PACE * 0.5, "little by little: " + seen);
	}

	@Test
	void itSlowsDownAlongWithThePilot() {
		Seen seen = flight(400, 60, t -> t < 100 ? t * PACE : 100 * PACE + PACE * (1 - Math.pow(0.9, t - 100)) / 0.1, t -> t);
		assertTrue(seen.slowest() > -0.1, "no step back: " + seen);
		assertEquals(0, seen.last(), 0.01);
	}
}
