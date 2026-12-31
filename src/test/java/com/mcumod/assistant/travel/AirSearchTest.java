package com.mcumod.assistant.travel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.assistant.travel.AirSearch.Cell;
import com.mcumod.assistant.travel.AirSearch.Goal;
import com.mcumod.assistant.travel.AirSearch.Grid;
import com.mcumod.assistant.travel.AirSearch.State;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class AirSearchTest {

	/** Room for a body two blocks high; roomy with nothing around it. */
	private static Grid grid(Predicate<Cell> solid) {
		return (x, y, z) -> {
			if (solid.test(new Cell(x, y, z)) || solid.test(new Cell(x, y + 1, z))) return Grid.SHUT;
			for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) if (solid.test(new Cell(x + dx, y + dy, z + dz))) return Grid.TIGHT;
			return Grid.ROOMY;
		};
	}

	private static Goal to(Cell end) {
		return new Goal() {
			@Override
			public boolean isReached(int x, int y, int z) {
				return new Cell(x, y, z).equals(end);
			}

			@Override
			public double left(int x, int y, int z) {
				return end.from(new Cell(x, y, z));
			}
		};
	}

	private static AirSearch run(Grid grid, Cell from, Cell to, int most) {
		AirSearch search = new AirSearch(grid, from, to(to), most);
		while (search.step(100) == State.SEARCHING) ;
		return search;
	}

	private static void isFlown(Grid grid, List<Cell> path) {
		for (int i = 0; i + 1 < path.size(); i++) {
			Cell a = path.get(i), b = path.get(i + 1);
			for (int t = 0; t <= 200; t++) {
				double k = t / 200.0;
				Cell at = new Cell((int) Math.round(a.x() + k * (b.x() - a.x())), (int) Math.round(a.y() + k * (b.y() - a.y())), (int) Math.round(a.z() + k * (b.z() - a.z())));
				assertTrue(grid.at(at.x(), at.y(), at.z()) != Grid.SHUT, "through a wall at " + at + " between " + a + " and " + b);
			}
		}
	}

	@Test
	void nothingInTheWayIsOneLine() {
		AirSearch search = run(grid(c -> false), new Cell(-5, 60, -5), new Cell(30, 75, -40), 20000);
		assertEquals(State.FOUND, search.state());
		assertEquals(List.of(new Cell(-5, 60, -5), new Cell(30, 75, -40)), search.path());
	}

	@Test
	void aroundAWall() {
		Grid grid = grid(c -> c.x() == 10 && c.y() < 90 && Math.abs(c.z()) < 15 || c.y() < 60);
		AirSearch search = run(grid, new Cell(0, 64, 0), new Cell(20, 64, 0), 60000);
		assertEquals(State.FOUND, search.state());
		isFlown(grid, search.path());
	}

	/** A house: one door, two blocks high. */
	@Test
	void outByTheOnlyDoor() {
		Grid grid = grid(c -> {
			boolean shell = Math.abs(c.x()) <= 5 && Math.abs(c.z()) <= 5 && c.y() >= 60 && c.y() <= 66 && (Math.abs(c.x()) == 5 || Math.abs(c.z()) == 5 || c.y() == 60 || c.y() == 66);
			return c.y() < 60 || shell && !(c.x() == 5 && c.z() == 2 && (c.y() == 61 || c.y() == 62));
		});
		AirSearch search = run(grid, new Cell(-3, 61, -3), new Cell(-20, 70, 0), 60000);
		assertEquals(State.FOUND, search.state());
		assertTrue(search.path().size() > 3);
		isFlown(grid, search.path());
	}

	@Test
	void shutInItSaysSo() {
		Grid grid = grid(c -> Math.max(Math.abs(c.x()), Math.max(Math.abs(c.y() - 62), Math.abs(c.z()))) == 3);
		assertEquals(State.NONE, run(grid, new Cell(0, 61, 0), new Cell(3, 80, 0), 60000).state());
	}

	/** The end is shut: as near as one gets. */
	@Test
	void asNearAsItGets() {
		Grid grid = grid(c -> c.y() < 40);
		AirSearch search = run(grid, new Cell(0, 60, 0), new Cell(30, 30, 0), 3000);
		assertEquals(State.PARTLY, search.state());
		assertTrue(search.path().getLast().from(new Cell(30, 30, 0)) < 12);
		isFlown(grid, search.path());
	}

	@Test
	void farBelowZeroToo() {
		assertEquals(State.FOUND, run(grid(c -> c.y() < -60), new Cell(-1000000, -40, 2000000), new Cell(-1000020, -55, 1999990), 20000).state());
	}
}
