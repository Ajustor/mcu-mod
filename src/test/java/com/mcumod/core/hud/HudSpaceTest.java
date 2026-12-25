package com.mcumod.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.hud.HudSpace.Area;
import com.mcumod.core.hud.HudSpace.Spot;
import java.util.List;
import org.junit.jupiter.api.Test;

class HudSpaceTest {

	@Test
	void inTheMiddleWhenNothingIsThere() {
		assertEquals(new Spot(387, 54), HudSpace.column(427, 240, 40, 132, List.of()));
	}

	@Test
	void aMapElsewhereChangesNothing() {
		assertEquals(new Spot(387, 54), HudSpace.column(427, 240, 40, 132, List.of(new Area(4, 4, 104, 104))));
	}

	@Test
	void belowAMapInTheCorner() {
		assertEquals(new Spot(387, 74), HudSpace.column(427, 240, 40, 132, List.of(new Area(355, 5, 422, 70))));
	}

	@Test
	void besideAMapThatLeavesNoRoomBelow() {
		List<Area> map = List.of(new Area(323, 5, 422, 104), new Area(330, 104, 420, 126));
		Spot spot = HudSpace.column(427, 240, 40, 132, map);
		assertEquals(279, spot.x());
		assertEquals(54, spot.y());
		assertTrue(map.stream().noneMatch(area -> area.meets(spot.x(), spot.y(), 40, 132)));
	}

	@Test
	void whereItWasWhenTheMapIsEverywhere() {
		assertEquals(new Spot(387, 54), HudSpace.column(427, 240, 40, 132, List.of(new Area(0, 0, 427, 240))));
	}
}
