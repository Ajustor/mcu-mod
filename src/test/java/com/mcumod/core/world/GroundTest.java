package com.mcumod.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GroundTest {

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void aSlopeIsKnownBetweenItsHeights() {
		Ground ground = Ground.measure((x, z) -> x / 4, Ground.Cover.GRASS);
		assertEquals(2, ground.at(8, 0), 1e-9);
		assertEquals(2.5, ground.at(10, 3), 1e-9);
		assertEquals(8, ground.at(1000, 0), 1e-9, "beyond what is known, as at the edge");
		assertEquals(4, ground.spread(8));
		assertEquals(0, ground.level(12));
	}

	@Test
	void chanceDependsOnThePlaceAlone() {
		Grain grain = new Grain(42), same = new Grain(42), other = new Grain(43);
		int differ = 0;
		double sum = 0;
		for (int x = -20; x < 20; x++) for (int z = -20; z < 20; z++) {
			double here = grain.at(x, 3, z);
			assertEquals(here, same.at(x, 3, z));
			assertTrue(here >= 0 && here < 1);
			if (here != other.at(x, 3, z)) differ++;
			sum += here;
			double patch = grain.patch(x, z, 9);
			assertTrue(patch >= 0 && patch <= 1 && Math.abs(patch - grain.patch(x + 1, z, 9)) < 0.35, "patches have no hard edge");
		}
		assertTrue(differ > 1590);
		assertEquals(0.5, sum / 1600, 0.05);
		assertTrue(List.of(1, 2, 3).contains(grain.pick(List.of(1, 2, 3), 5, 6, 7)));
	}
}
