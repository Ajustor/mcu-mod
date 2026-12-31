package com.mcumod.phases.phase3.morag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase3.morag.TempleWays.Place;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TempleWaysTest {

	@Test
	void oneStandsAtEachPlaceAndWalksToTheNext() {
		StringBuilder wrong = new StringBuilder();
		for (Place one : Place.values()) {
			if (!MoragLandTest.stands(one.x, one.y, one.z, true)) wrong.append(one).append(" is no place to stand; ");
			Map<Long, Integer> far = MoragLandTest.walk(new int[]{one.x, one.y, one.z}, false, true, false);
			for (Place next : one.next()) {
				int straight = Math.abs(one.x - next.x) + Math.abs(one.z - next.z);
				Integer steps = far.get(MoragLandTest.key(next.x, next.y, next.z));
				if (steps == null || steps > straight * 1.3 + 14) wrong.append(one).append(" to ").append(next).append(": ").append(steps).append(" steps for ").append(straight).append("; ");
				assertTrue(Math.hypot(one.x - next.x, one.z - next.z) < 27, one + " to " + next + " is further than they find their way");
			}
		}
		assertEquals("", wrong.toString());
	}

	@Test
	void everyPlaceIsReachedFromEveryOther() {
		for (Place one : Place.values()) for (Place other : Place.values()) {
			List<Place> way = TempleWays.way(one, other, Tide.LOW);
			assertEquals(one, way.getFirst());
			assertEquals(other, way.getLast());
			for (int i = 0; i + 1 < way.size(); i++) assertTrue(way.get(i).next().contains(way.get(i + 1)));
		}
	}

	@Test
	void theHighSeaIsGoneRoundWhenThereIsAWayRound() {
		assertTrue(TempleWays.way(Place.HALL, Place.LANDING, Tide.LOW).contains(Place.GATE));
		List<Place> high = TempleWays.way(Place.HALL, Place.LANDING, Tide.HIGH);
		assertTrue(high.contains(Place.DOOR) && high.stream().noneMatch(p -> p.isWet(Tide.HIGH)), high.toString());
		assertTrue(TempleWays.way(Place.HALL, Place.CRYPT, Tide.HIGH).contains(Place.STAIR_FOOT), "whoever hides in the water is looked for there");
	}

	@Test
	void theNextStepIsNeverBackwards() {
		assertEquals(Place.INNER, TempleWays.onTheWay(0.5, 65, -57, Place.ORB, Tide.LOW));
		assertEquals(Place.HALL, TempleWays.onTheWay(0.5, 65, -46, Place.ORB, Tide.LOW));
		assertNull(TempleWays.onTheWay(1, 65, -68, Place.ORB, Tide.LOW));
		// Over one's head is another storey.
		assertEquals(Place.CISTERN, TempleWays.near(-12, 52, -20));
		assertEquals(Place.CISTERN_TOP, TempleWays.near(-15, 65, -25));
	}

	@Test
	void twoFieldsShutTwoWays() {
		assertTrue(TempleWays.isShut(Place.FIELD, Place.INNER) && TempleWays.isShut(Place.TUNNEL, Place.INSIDE));
		assertTrue(!TempleWays.isShut(Place.HALL, Place.FIELD));
	}
}
