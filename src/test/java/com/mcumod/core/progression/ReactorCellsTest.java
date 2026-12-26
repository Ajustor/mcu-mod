package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.ReactorCells.Kind;
import com.mcumod.phases.phase1.ability.HoverFlight;
import org.junit.jupiter.api.Test;

class ReactorCellsTest {

	private static final ReactorCells FULL = new ReactorCells(3, 3, 3);

	/** Seconds in the air on a full gauge. */
	private static float flight(ArcReactor reactor, ReactorCells cells, float drain) {
		return ResourceType.ARC_ENERGY.max() / (HoverFlight.ARC_PER_TICK * drain / cells.worth(reactor)) / 20;
	}

	@Test
	void aFlightLastsLongerWithEachReactor() {
		assertEquals(83, flight(ArcReactor.PALLADIUM, ReactorCells.NONE, 1), 2);
		float before = 0;
		for (ArcReactor reactor : ArcReactor.values()) {
			float now = flight(reactor, ReactorCells.NONE, 1);
			assertTrue(now > before);
			before = now;
		}
		assertTrue(flight(ArcReactor.NANOTECH, FULL, 0.6f) < 11 * 60, "it still runs out");
	}

	@Test
	void theFirstReactorFiresFortyTimes() {
		assertEquals(41, (int) (1000 / (60 / ReactorCells.NONE.worth(ArcReactor.PALLADIUM))));
	}

	@Test
	void fillsUpFastWithoutASuitAndSlowlyInOne() {
		assertEquals(33, 1000 / ReactorCells.NONE.refill(false, false) / 20, 1);
		assertEquals(13, 1000 / FULL.refill(false, false) / 20, 1);
		assertEquals(500, 1000 / ReactorCells.NONE.refill(true, false) / 20, 1);
		assertEquals(125, 1000 / FULL.refill(true, false) / 20, 1);
		assertEquals(0, FULL.refill(true, true));
	}

	@Test
	void threeOfEachAtMost() {
		ReactorCells cells = ReactorCells.NONE;
		for (int i = 0; i < 3; i++) cells = cells.with(Kind.COIL);
		assertEquals(new ReactorCells(0, 3, 0), cells);
		assertSame(cells, cells.with(Kind.COIL));
	}
}
