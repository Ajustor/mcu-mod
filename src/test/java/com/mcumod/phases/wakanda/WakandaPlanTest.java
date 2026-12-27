package com.mcumod.phases.wakanda;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.wakanda.WakandaPlan.Mat;
import com.mcumod.phases.wakanda.WakandaPlan.Place;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Walks through the city as somebody would, without breaking or placing anything. */
class WakandaPlanTest {

	private record Spot(int x, int y, int z) {
	}

	private static boolean fits(int x, int y, int z) {
		return WakandaPlan.at(x, y, z).open() && WakandaPlan.at(x, y + 1, z).open();
	}

	private static boolean stands(int x, int y, int z) {
		return fits(x, y, z) && (WakandaPlan.at(x, y - 1, z).solid() || WakandaPlan.at(x, y, z) == Mat.LADDER_NORTH);
	}

	private static Set<Spot> walk(Spot from) {
		Set<Spot> seen = new HashSet<>(Set.of(from));
		ArrayDeque<Spot> next = new ArrayDeque<>(seen);
		while (!next.isEmpty()) {
			Spot at = next.poll();
			for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = at.x + way[0], z = at.z + way[1];
				for (int y = at.y + 1; y >= at.y - 3; y--) {
					if (y > at.y && !WakandaPlan.at(at.x, at.y + 2, at.z).open()) continue;
					if (y < at.y && !fits(x, y + 1, z)) break;
					if (stands(x, y, z)) {
						Spot there = new Spot(x, y, z);
						if (seen.add(there)) next.add(there);
						break;
					}
				}
			}
			if (WakandaPlan.at(at.x, at.y, at.z) == Mat.LADDER_NORTH && fits(at.x, at.y + 1, at.z)) {
				Spot up = new Spot(at.x, at.y + 1, at.z);
				if (seen.add(up)) next.add(up);
			}
		}
		return seen;
	}

	@Test
	void nothingHangsInTheAir() {
		Set<Spot> held = new HashSet<>();
		ArrayDeque<Spot> next = new ArrayDeque<>();
		for (int x = -60; x <= 60; x++) for (int z = -60; z <= 60; z++) if (WakandaPlan.at(x, 0, z) != Mat.AIR) {
			Spot spot = new Spot(x, 0, z);
			held.add(spot);
			next.add(spot);
		}
		while (!next.isEmpty()) {
			Spot at = next.poll();
			// By a face or an edge: a rounded roof goes up in steps.
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
				if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 2) continue;
				Spot there = new Spot(at.x + dx, at.y + dy, at.z + dz);
				if (there.y > 0 && there.y <= WakandaPlan.HIGHEST && WakandaPlan.at(there.x, there.y, there.z).solid() && held.add(there)) next.add(there);
			}
		}
		StringBuilder hanging = new StringBuilder();
		for (int x = -60; x <= 60; x++) for (int z = -60; z <= 60; z++) for (int y = 1; y <= WakandaPlan.HIGHEST; y++) {
			if (WakandaPlan.at(x, y, z).solid() && !held.contains(new Spot(x, y, z))) hanging.append(WakandaPlan.at(x, y, z)).append(" at ").append(x).append(' ').append(y).append(' ').append(z).append("; ");
		}
		assertEquals("", hanging.toString());
	}

	@Test
	void everyPlaceAndEverybodyIsReachedFromTheGate() {
		Set<Spot> reached = walk(new Spot(Place.GATE.x, Place.GATE.y, Place.GATE.z));
		StringBuilder missed = new StringBuilder();
		for (int[] spot : WakandaPlan.spots()) {
			if (!reached.contains(new Spot(spot[0], spot[1], spot[2]))) missed.append(' ').append(spot[0]).append(',').append(spot[1]).append(',').append(spot[2]).append(" on ").append(WakandaPlan.at(spot[0], spot[1] - 1, spot[2])).append(" in ").append(WakandaPlan.at(spot[0], spot[1], spot[2]));
		}
		assertEquals("", missed.toString());
	}

	@Test
	void oneComesBackFromEverywhereOneMayGo() {
		Spot gate = new Spot(Place.GATE.x, Place.GATE.y, Place.GATE.z);
		Set<Spot> reached = walk(gate), home = new HashSet<>();
		// Everything that leads to the gate, by steps: whatever is not in it is a trap.
		java.util.Map<Spot, java.util.List<Spot>> back = new java.util.HashMap<>();
		for (Spot spot : reached) for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int up = 1; up >= -3; up--) {
			Spot there = new Spot(spot.x + way[0], spot.y + up, spot.z + way[1]);
			if (up > 0 && !WakandaPlan.at(spot.x, spot.y + 2, spot.z).open() || !reached.contains(there)) continue;
			back.computeIfAbsent(there, s -> new java.util.ArrayList<>()).add(spot);
		}
		for (Spot spot : reached) if (WakandaPlan.at(spot.x, spot.y, spot.z) == Mat.LADDER_NORTH) {
			back.computeIfAbsent(new Spot(spot.x, spot.y + 1, spot.z), s -> new java.util.ArrayList<>()).add(spot);
			back.computeIfAbsent(new Spot(spot.x, spot.y - 1, spot.z), s -> new java.util.ArrayList<>()).add(spot);
		}
		ArrayDeque<Spot> next = new ArrayDeque<>(Set.of(gate));
		home.add(gate);
		while (!next.isEmpty()) for (Spot from : back.getOrDefault(next.poll(), java.util.List.of())) if (home.add(from)) next.add(from);
		reached.removeAll(home);
		assertTrue(reached.isEmpty(), () -> reached.size() + " traps, such as " + reached.iterator().next());
	}

	@Test
	void everythingFitsUnderTheDome() {
		for (int x = -60; x <= 60; x++) for (int z = -60; z <= 60; z++) for (int y = 1; y <= WakandaPlan.HIGHEST; y++) {
			if (!WakandaPlan.at(x, y, z).solid()) continue;
			assertTrue(Math.sqrt(x * x + z * z + (y + WakandaPlan.SUNK) * (y + WakandaPlan.SUNK)) < WakandaPlan.RADIUS - 2, x + " " + y + " " + z);
			assertTrue(Math.hypot(x, z) <= WakandaPlan.CORE + 0.5, "outside of what is hidden");
		}
	}

	@Test
	void theWaterStaysWhereItIs() {
		for (int x = -58; x <= 58; x++) for (int z = -58; z <= 58; z++) for (int y = WakandaPlan.LOWEST + 1; y < WakandaPlan.HIGHEST; y++) {
			if (WakandaPlan.at(x, y, z) != Mat.WATER) continue;
			String here = x + " " + y + " " + z;
			assertTrue(!WakandaPlan.at(x, y - 1, z).open(), "it would fall at " + here);
			for (int[] way : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				Mat beside = WakandaPlan.at(x + way[0], y, z + way[1]);
				boolean lip = WakandaPlan.at(x, y - 1, z) == Mat.FALLS;
				assertTrue(lip || beside.solid() || beside == Mat.WATER || beside == Mat.FALLS, "it would run out at " + here + " into " + beside);
			}
		}
	}

	@Test
	void theLandMeetsTheCity() {
		assertEquals(70, WakandaPlan.land(20, 90, 70));
		assertEquals(90, WakandaPlan.land(WakandaPlan.RIM, 90, 70));
		int before = 70;
		for (int far = WakandaPlan.CORE; far <= WakandaPlan.RIM; far++) {
			int here = WakandaPlan.land(far, 82, 70);
			assertTrue(here >= before && here - before <= 1, "a step one climbs, at " + far);
			before = here;
		}
	}
}
