package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class FlightLeadTest {

	@Test
	void nobodyWhoGoesAtAnOrdinaryPaceIsGivenAnything() {
		assertTrue(FlightLeadRules.ahead(0, 0, 12).isEmpty());
		assertTrue(FlightLeadRules.ahead(1, 0.5, 12).isEmpty());
	}

	@Test
	void theFastestHaveTheWholeWayBeforeThem() {
		List<int[]> north = FlightLeadRules.ahead(0, -4.9, 12);
		assertTrue(north.stream().allMatch(at -> at[0] == 0 && at[1] < 0));
		assertTrue(-north.getLast()[1] + FlightLeadRules.WIDE >= 12, "as far as one sees");
		assertTrue(-north.getFirst()[1] - FlightLeadRules.WIDE <= 1, "and from where one is");
		for (int i = 1; i < north.size(); i++) assertTrue(north.get(i - 1)[1] - north.get(i)[1] <= 2 * FlightLeadRules.WIDE + 1, "without a gap");
	}

	@Test
	void itGoesTheWayTheyGo() {
		int[] last = FlightLeadRules.ahead(3, 3, 10).getLast();
		assertEquals(last[0], last[1]);
		assertTrue(last[0] > 0);
	}

	@Test
	void aShortSightAsksForLess() {
		assertTrue(FlightLeadRules.ahead(0, 5, 5).size() < FlightLeadRules.ahead(0, 5, 16).size());
	}
}
