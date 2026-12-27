package com.mcumod.core.energy;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.energy.GroundSheet.Column;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** The ground carried inwards from the edge of a dome. */
class GroundSheetTest {

	private static final int DRY = Column.DRY, SIZE = 41, MIDDLE = 20, GRASS = 1, SAND = 2, SNOW = 3;

	private interface Land {
		Column at(int x, int z);
	}

	private static boolean[] round(double radius) {
		boolean[] hole = new boolean[SIZE * SIZE];
		for (int i = 0; i < hole.length; i++) hole[i] = Math.hypot(i % SIZE - MIDDLE, i / SIZE - MIDDLE) < radius;
		return hole;
	}

	private static Column[] spread(boolean[] hole, Land land) {
		Column[] edge = new Column[SIZE * SIZE];
		for (int i = 0; i < edge.length; i++) if (!hole[i]) edge[i] = land.at(i % SIZE, i / SIZE);
		return GroundSheet.spread(SIZE, hole, edge);
	}

	private static Column at(Column[] sheet, int x, int z) {
		return sheet[z * SIZE + x];
	}

	@Test
	void levelLandGivesALevelSheet() {
		boolean[] hole = round(16);
		Column[] sheet = spread(hole, (x, z) -> new Column(64, DRY, GRASS));
		for (int i = 0; i < sheet.length; i++) {
			if (hole[i]) assertEquals(new Column(64, DRY, GRASS), sheet[i]);
			else assertNull(sheet[i]);
		}
	}

	@Test
	void aSlopeGoesOnThroughIt() {
		boolean[] hole = round(16);
		Column[] sheet = spread(hole, (x, z) -> new Column(60 + (int) Math.round(x * 0.5 + z * 0.25), DRY, GRASS));
		for (int i = 0; i < sheet.length; i++) if (hole[i]) {
			double plane = 60 + i % SIZE * 0.5 + i / SIZE * 0.25;
			assertTrue(Math.abs(sheet[i].height() - plane) <= 1.01, "at " + i % SIZE + " " + i / SIZE + ": " + sheet[i].height() + " for " + plane);
		}
	}

	@Test
	void itJoinsTheLandWithoutAStep() {
		boolean[] hole = round(17);
		// Rolling hills, never steeper than one block at a time.
		Land land = (x, z) -> new Column(70 + (int) Math.round(3 * Math.sin(x * 0.2) + 3 * Math.cos(z * 0.17)), DRY, GRASS);
		Column[] sheet = spread(hole, land);
		for (int z = 1; z < SIZE - 1; z++) for (int x = 1; x < SIZE - 1; x++) if (hole[z * SIZE + x]) {
			for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nx = x + side[0], nz = z + side[1];
				Column next = hole[nz * SIZE + nx] ? at(sheet, nx, nz) : land.at(nx, nz);
				assertTrue(Math.abs(next.height() - at(sheet, x, z).height()) <= 1, "a step at " + x + " " + z);
			}
		}
	}

	@Test
	void waterComesInWhereTheEdgeIsWater() {
		boolean[] hole = round(16);
		Column[] sheet = spread(hole, (x, z) -> x < MIDDLE ? new Column(50, 62, SAND) : new Column(63 + (x - MIDDLE) / 5, DRY, GRASS));
		Column sea = at(sheet, MIDDLE - 10, MIDDLE), land = at(sheet, MIDDLE + 10, MIDDLE);
		assertTrue(sea.wet());
		assertEquals(62, sea.level());
		assertTrue(sea.height() < 62 && sea.height() >= 50);
		assertEquals(SAND, sea.look());
		assertFalse(land.wet());
		assertEquals(GRASS, land.look());
		for (int i = 0; i < sheet.length; i++) if (hole[i] && !sheet[i].wet()) for (int side : new int[] {1, -1, SIZE, -SIZE}) {
			if (hole[i + side] && sheet[i + side].wet()) assertTrue(sheet[i].height() >= 62, "water stands above the land");
		}
	}

	@Test
	void theLandRunsDownToTheWater() {
		boolean[] hole = round(16);
		// The sea on one side, a hill twenty blocks high on the other.
		Column[] sheet = spread(hole, (x, z) -> x < MIDDLE ? new Column(50, 62, SAND) : new Column(82, DRY, GRASS));
		int shores = 0;
		for (int z = MIDDLE - 8; z <= MIDDLE + 8; z++) for (int x = 1; x < SIZE - 1; x++) if (hole[z * SIZE + x] && !at(sheet, x, z).wet() && at(sheet, x - 1, z) != null && at(sheet, x - 1, z).wet()) {
			shores++;
			assertTrue(at(sheet, x, z).height() - 62 <= 3, "a cliff at " + x + " " + z + ": " + at(sheet, x, z).height());
		}
		assertTrue(shores > 10);
		assertTrue(at(sheet, MIDDLE + 14, MIDDLE).height() > 78, "the hill is still one");
	}

	@Test
	void waterNeverStandsAboveTheLandBesideIt() {
		boolean[] hole = round(12);
		// A tarn on one side of a hill that goes down on the other.
		Column[] sheet = spread(hole, (x, z) -> z < MIDDLE - 8 ? new Column(80, 84, SAND) : new Column(70, DRY, GRASS));
		for (int i = 0; i < sheet.length; i++) if (hole[i] && sheet[i].wet()) for (int side : new int[] {1, -1, SIZE, -SIZE}) {
			int height = hole[i + side] ? sheet[i + side].surface() : (i + side) / SIZE < MIDDLE - 8 ? 84 : 70;
			assertTrue(height >= 84, "it would run out");
		}
	}

	@Test
	void whatIsHighTakesAfterWhatIsHigh() {
		boolean[] hole = round(16);
		Column[] sheet = spread(hole, (x, z) -> new Column(100 + x, DRY, 100 + x > 120 ? SNOW : GRASS));
		assertEquals(SNOW, at(sheet, MIDDLE + 8, MIDDLE).look());
		assertEquals(GRASS, at(sheet, MIDDLE - 8, MIDDLE).look());
	}

	@Test
	void nothingAroundGivesNothing() {
		boolean[] hole = round(9);
		for (Column column : spread(hole, (x, z) -> null)) assertNull(column);
		// Land on one side only, the void on the other: it hangs on to what there is.
		Column[] sheet = spread(hole, (x, z) -> x < MIDDLE ? new Column(60, DRY, GRASS) : null);
		assertNotNull(at(sheet, MIDDLE + 5, MIDDLE));
		assertEquals(60, at(sheet, MIDDLE + 5, MIDDLE).height());
	}

	@Test
	void twoHolesDoNotMindEachOther() {
		boolean[] hole = new boolean[SIZE * SIZE];
		for (int i = 0; i < hole.length; i++) {
			int x = i % SIZE, z = i / SIZE;
			hole[i] = z > 10 && z < 30 && (x > 3 && x < 12 || x > 28 && x < 37);
		}
		Column[] sheet = spread(hole, (x, z) -> x < MIDDLE ? new Column(60, DRY, GRASS) : new Column(90, DRY, SAND));
		assertEquals(new Column(60, DRY, GRASS), at(sheet, 8, 20));
		assertEquals(new Column(90, DRY, SAND), at(sheet, 32, 20));
	}

	@Test
	void theSameEdgeAlwaysGivesTheSameSheet() {
		boolean[] hole = round(15);
		IntFunction<Column[]> once = seed -> spread(hole, (x, z) -> new Column(64 + (x * 31 + z * 17) % 5, (x * z) % 7 == 0 ? 66 : DRY, x * z % 3));
		assertArrayEquals(once.apply(0), once.apply(1));
	}
}
