package com.mcumod.phases.invasion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.invasion.InvasionRules.Stage;
import com.mcumod.phases.invasion.InvasionRules.Wave;
import com.mcumod.phases.invasion.entity.Flight;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class InvasionRulesTest {

	@Test
	void onlyTheLastWaveHasALeviathanAndOneOnly() {
		for (int players = 1; players <= 8; players++) for (int n = 1; n <= InvasionRules.LAST; n++) {
			assertEquals(n == InvasionRules.LAST ? 1 : 0, InvasionRules.wave(n, players).leviathans());
		}
		assertEquals(0, InvasionRules.wave(1, 4).chariots(), "the first wave comes on foot");
	}

	@Test
	void moreOfThemForMorePlayersButNeverTooMany() {
		assertTrue(InvasionRules.wave(3, 2).size() > InvasionRules.wave(3, 1).size());
		assertEquals(InvasionRules.wave(2, 1), InvasionRules.wave(2, 0));
		assertEquals(14, InvasionRules.cap(1, 5));
		assertEquals(20, InvasionRules.cap(2, 5));
		assertEquals(32, InvasionRules.cap(50, 5));
		assertTrue(InvasionRules.wave(InvasionRules.LAST, 1).size() <= InvasionRules.cap(1, 5));
	}

	@Test
	void aServerThatToilsGetsFewer() {
		assertTrue(InvasionRules.cap(4, 30) < InvasionRules.cap(4, 10));
		assertEquals(16, InvasionRules.cap(50, 45));
	}

	@Test
	void aWaveEndsWhenFewAreLeftOrWhenItDrags() {
		assertTrue(InvasionRules.over(2, false, 10));
		assertFalse(InvasionRules.over(3, false, 10));
		assertFalse(InvasionRules.over(1, true, 10), "not while the Leviathan flies");
		assertTrue(InvasionRules.over(9, true, InvasionRules.LONGEST));
	}

	@Test
	void theScepterOnlyWorksOnceTheLastAreThrough() {
		assertFalse(InvasionRules.canClose(Stage.OPENING, 0, 0));
		assertFalse(InvasionRules.canClose(Stage.WAVES, InvasionRules.LAST - 1, 0));
		assertFalse(InvasionRules.canClose(Stage.WAVES, InvasionRules.LAST, 1));
		assertTrue(InvasionRules.canClose(Stage.WAVES, InvasionRules.LAST, 0));
		assertTrue(InvasionRules.canClose(Stage.HOLD, InvasionRules.LAST, 3));
		assertFalse(InvasionRules.canClose(Stage.CLOSING, InvasionRules.LAST, 0));
	}

	@Test
	void reinforcementsRunOut() {
		assertTrue(InvasionRules.reinforces(0, 2, 14));
		assertFalse(InvasionRules.reinforces(0, 9, 14));
		assertFalse(InvasionRules.reinforces(InvasionRules.BATCHES, 0, 14));
	}

	@Test
	void theBarNeverLeavesItsFrame() {
		assertEquals(0f, InvasionRules.bar(3, 0));
		assertEquals(1f, InvasionRules.bar(30, 6), "the soldiers a Leviathan drops are more than the wave had");
	}

	@Test
	void whatIsSavedComesBack() {
		InvasionState state = new InvasionState(new BlockPos(3, 90, -7), Stage.WAVES, 412, 3, 11, new Wave(2, 1, 0, 1), List.of(new UUID(1, 2), new UUID(3, 4)), 2, 60);
		assertEquals(state, InvasionState.CODEC.parse(JsonOps.INSTANCE, InvasionState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow()).getOrThrow());
	}

	@Test
	void theHoleOpensStaysAndCloses() {
		SkyHole opening = new SkyHole(BlockPos.ZERO, 90, SkyHole.Phase.OPENING, 1000, 0);
		assertEquals(0f, opening.width(1000));
		assertEquals(1f, opening.width(1000 + SkyHole.OPENS), 1e-4);
		float before = -1;
		for (int t = 0; t <= SkyHole.OPENS; t++) {
			assertTrue(opening.width(1000 + t) >= before);
			before = opening.width(1000 + t);
		}
		SkyHole closing = new SkyHole(BlockPos.ZERO, 90, SkyHole.Phase.CLOSING, 1000, 0.5f);
		assertEquals(0.5f, closing.width(1000), "from where it was, not from wide open");
		assertEquals(0f, closing.width(1000 + SkyHole.CLOSES), 1e-4);
		assertEquals(0f, closing.storm(1000 + SkyHole.CLOSES), 1e-4);
	}

	@Test
	void theHoleKeepsAwayFromTheClouds() {
		for (int device = -60; device < 320; device++) {
			int plane = SkyHole.planeAbove(device);
			assertTrue(Math.abs(plane - 194) >= 26, "machine at " + device + ", hole at " + plane);
			assertTrue(plane - device >= 60, "machine at " + device + ", hole at " + plane);
		}
	}

	@Test
	void whatFliesTurnsWithoutEverStopping() {
		Vec3 way = new Vec3(0, 0, 1);
		for (int i = 0; i < 60; i++) {
			Vec3 next = Flight.steer(way, new Vec3(0, 0, -1), 0.8, 0.1);
			assertEquals(0.8, next.length(), 1e-6);
			assertTrue(Math.acos(Math.clamp(next.normalize().dot(way.normalize()), -1, 1)) < 0.1 + 1e-6);
			way = next;
		}
		assertTrue(way.z < -0.79, "it has turned round: " + way);
		assertEquals(0.8, Flight.steer(new Vec3(0, -1, 0), new Vec3(0, 1, 0), 0.8, 0.1).length(), 1e-6);
		assertEquals(Vec3.ZERO, Flight.steer(Vec3.ZERO, Vec3.ZERO, 1, 1));
	}

	@Test
	void theBodyFollowsTheWayOfTheHead() {
		Flight.Trail trail = new Flight.Trail(20);
		trail.reset(Vec3.ZERO, new Vec3(0, 0, 1));
		assertEquals(-12, trail.at(12).z, 1e-6);
		for (int i = 1; i <= 100; i++) trail.push(new Vec3(i * 0.5, 0, 0));
		assertEquals(50, trail.at(0).x, 1e-6);
		assertEquals(38.2, trail.at(11.8).x, 1e-6);
		assertEquals(10, trail.at(40).x, 1e-6, "beyond what it remembers, straight on");
		Vec3 still = trail.at(5);
		trail.push(new Vec3(50, 0, 0));
		assertEquals(still, trail.at(5));
	}

	/** Low passes over somebody in a street, between towers of any height, from any side. */
	@Test
	void aChariotGoesOverTheTowersAndNeverThroughThem() {
		int[][] towers = {{0, 0, 6, 29}, {26, 14, 5, 18}, {-24, 20, 6, 22}, {20, -28, 6, 24}, {-6, 44, 6, 16}};
		ToDoubleFunction<Vec3> ground = at -> {
			double high = 0;
			for (int[] t : towers) if (Math.abs(Math.floor(at.x) - t[0]) <= t[2] && Math.abs(Math.floor(at.z) - t[1]) <= t[2]) high = Math.max(high, t[3] + 1);
			return high;
		};
		Random random = new Random(7);
		Vec3 target = new Vec3(12.5, 0, 40.5), at = new Vec3(0, 50, 0), way = new Vec3(0, -0.85, 0);
		int low = 0;
		for (int pass = 0; pass < 400; pass++) {
			double angle = random.nextDouble() * Math.PI * 2;
			Vec3 from = target.add(Math.cos(angle) * 38, 15, Math.sin(angle) * 38);
			for (int i = 0; i < 300; i++) {
				boolean comes = i >= 140;
				Vec3 to = comes ? target.add(0, 4.2, 0) : from;
				if (comes && at.subtract(to).horizontalDistance() < 5) break;
				way = Flight.steer(way, to.subtract(at), 0.85, 0.075);
				Vec3 next = Flight.over(ground, at, way, comes ? 2.6 : 5, 0.915, 40);
				assertTrue(next.distanceTo(at) < 2, "it leaps from " + at + " to " + next);
				at = next;
				assertTrue(at.y >= ground.applyAsDouble(at), "through a tower at " + at);
				if (at.y < 6) low++;
			}
		}
		assertTrue(low > 400, "it still comes down to whoever is in the street: " + low);
	}
}
