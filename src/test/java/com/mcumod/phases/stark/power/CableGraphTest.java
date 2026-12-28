package com.mcumod.phases.stark.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CableGraphTest {

	private record Spot(int x, int y) {
	}

	/** Drawn: {@code #} a cable, a letter a machine, a small one only on the side of the cable to its left. */
	private record Drawing(String... rows) implements CableGraph.Place<Spot> {

		char at(Spot spot) {
			return spot.y < 0 || spot.y >= rows.length || spot.x < 0 || spot.x >= rows[spot.y].length() ? ' ' : rows[spot.y].charAt(spot.x);
		}

		@Override
		public List<Spot> around(Spot at) {
			return List.of(new Spot(at.x + 1, at.y), new Spot(at.x - 1, at.y), new Spot(at.x, at.y + 1), new Spot(at.x, at.y - 1));
		}

		@Override
		public boolean isCable(Spot at) {
			return at(at) == '#';
		}

		@Override
		public boolean isMachine(Spot at, Spot cable) {
			return Character.isUpperCase(at(at)) || Character.isLowerCase(at(at)) && cable.x < at.x;
		}
	}

	@Test
	void machinesAreFoundAtTheEndOfTheCables() {
		CableGraph<Spot> graph = CableGraph.from(new Spot(1, 0), new Drawing("A###B", "  #  ", "  C  "));
		assertEquals(4, graph.cables().size());
		assertEquals(Set.of(new Spot(0, 0), new Spot(4, 0), new Spot(2, 2)), graph.machines().keySet());
	}

	@Test
	void aRingEnds() {
		CableGraph<Spot> graph = CableGraph.from(new Spot(0, 0), new Drawing("####", "#A #", "####"));
		assertEquals(10, graph.cables().size());
		assertEquals(Map.of(new Spot(1, 1), 3), Map.of(new Spot(1, 1), graph.machines().get(new Spot(1, 1)).size()));
		assertEquals(1, graph.machines().size());
	}

	@Test
	void itStopsAtMachinesAndWhereTheCableIsCut() {
		Drawing drawing = new Drawing("##M## ##N");
		assertEquals(Set.of(new Spot(0, 0), new Spot(1, 0)), CableGraph.from(new Spot(0, 0), drawing).cables());
		assertEquals(Set.of(new Spot(3, 0), new Spot(4, 0)), CableGraph.from(new Spot(4, 0), drawing).cables());
	}

	@Test
	void aMachineOnlyCountsOnTheSidesItShows() {
		assertTrue(CableGraph.from(new Spot(1, 0), new Drawing("a#")).machines().isEmpty());
		assertEquals(1, CableGraph.from(new Spot(0, 0), new Drawing("#a")).machines().size());
	}
}
