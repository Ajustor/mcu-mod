package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.ResourceType;
import com.mcumod.core.progression.ReactorCells.Kind;
import com.mcumod.phases.phase1.ability.FlightBoost;
import com.mcumod.phases.phase1.ability.HoverFlight;
import org.junit.jupiter.api.Test;

class ReactorCellsTest {

	private static final ReactorCells FULL = new ReactorCells(3, 3, 3);

	/** Minutes in the air on a full gauge, what comes back on the way counted. */
	private static float flight(ArcReactor reactor, ReactorCells cells, float drain) {
		float worth = cells.worth(reactor), net = HoverFlight.ARC_PER_TICK * drain / worth - cells.refill(reactor, worth, true, true);
		return net <= 0 ? Float.POSITIVE_INFINITY : ResourceType.ARC_ENERGY.max() / net / 20 / 60;
	}

	/** Seconds to fill the gauge. */
	private static float fill(ArcReactor reactor, ReactorCells cells, boolean suited) {
		return ResourceType.ARC_ENERGY.max() / cells.refill(reactor, cells.worth(reactor), suited, false) / 20;
	}

	@Test
	void theFirstSuitsFlyForMinutesOnAnyReactor() {
		assertEquals(8, flight(ArcReactor.PALLADIUM, ReactorCells.NONE, 1), 0.5);
		assertEquals(15, flight(ArcReactor.REFINED, ReactorCells.NONE, 1), 0.5);
		assertEquals(30, flight(ArcReactor.NEW_ELEMENT, ReactorCells.NONE, 1), 1);
	}

	@Test
	void theMark7AndThoseAfterItFlyTwiceAsLong() {
		assertEquals(15, flight(ArcReactor.PALLADIUM, ReactorCells.NONE, 0.6f), 0.5);
		assertEquals(29, flight(ArcReactor.REFINED, ReactorCells.NONE, 0.6f), 1.5);
		assertEquals(58, flight(ArcReactor.NEW_ELEMENT, ReactorCells.NONE, 0.6f), 2.5);
	}

	@Test
	void theNanotechOneNeverComesDown() {
		for (float drain : new float[]{0.6f, 1, 2, 3}) assertEquals(Float.POSITIVE_INFINITY, flight(ArcReactor.NANOTECH, ReactorCells.NONE, drain));
	}

	/** Pushed as far as it goes, see FlightBoost: some minutes for the Mark 85, and no more. */
	@Test
	void evenTheNanotechOneComesDownWhenPushed() {
		float worth = ReactorCells.NONE.worth(ArcReactor.NANOTECH), last = Float.POSITIVE_INFINITY;
		for (float push : new float[]{0, 0.5f, 1}) {
			float back = ReactorCells.NONE.refill(ArcReactor.NANOTECH, worth, true, true, push);
			assertTrue(back < last);
			last = back;
		}
		float net = HoverFlight.ARC_PER_TICK * 0.45f * 6.8f * FlightBoost.hunger(1) / worth - last, minutes = ResourceType.ARC_ENERGY.max() / net / 20 / 60;
		assertTrue(minutes > 1.5 && minutes < 8, "" + minutes);
	}

	@Test
	void eachCellMakesAFlightLonger() {
		float bare = flight(ArcReactor.PALLADIUM, ReactorCells.NONE, 1);
		assertTrue(flight(ArcReactor.PALLADIUM, new ReactorCells(1, 0, 0), 1) > bare);
		assertTrue(flight(ArcReactor.PALLADIUM, new ReactorCells(0, 0, 1), 1) > bare);
	}

	@Test
	void theFirstReactorFiresTwoHundredTimes() {
		assertEquals(208, (int) (1000 / (60 / ReactorCells.NONE.worth(ArcReactor.PALLADIUM))));
	}

	@Test
	void fillsUpInAMinuteAtMostInASuit() {
		assertEquals(60, fill(ArcReactor.PALLADIUM, ReactorCells.NONE, true), 0.5);
		assertEquals(40, fill(ArcReactor.REFINED, ReactorCells.NONE, true), 0.5);
		assertEquals(25, fill(ArcReactor.NEW_ELEMENT, ReactorCells.NONE, true), 0.5);
		assertEquals(15, fill(ArcReactor.NANOTECH, ReactorCells.NONE, true), 0.5);
		assertEquals(24, fill(ArcReactor.PALLADIUM, FULL, true), 0.5);
	}

	@Test
	void neverSlowerWithoutASuit() {
		assertEquals(33, fill(ArcReactor.PALLADIUM, ReactorCells.NONE, false), 1);
		assertEquals(13, fill(ArcReactor.PALLADIUM, FULL, false), 1);
		for (ArcReactor reactor : ArcReactor.values()) for (ReactorCells cells : new ReactorCells[]{ReactorCells.NONE, FULL}) assertTrue(fill(reactor, cells, false) <= fill(reactor, cells, true));
	}

	@Test
	void threeOfEachAtMost() {
		ReactorCells cells = ReactorCells.NONE;
		for (int i = 0; i < 3; i++) cells = cells.with(Kind.COIL);
		assertEquals(new ReactorCells(0, 3, 0), cells);
		assertSame(cells, cells.with(Kind.COIL));
	}
}
