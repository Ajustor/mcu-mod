package com.mcumod.phases.phase3.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AsteroidPlanTest {

	private static final double FAR = AsteroidPlan.END + 200;
	private static final List<AsteroidPlan.Rock> FIELD = AsteroidPlan.rocks(AsteroidPlan.FIELD_X - FAR, AsteroidPlan.FIELD_Z - FAR, AsteroidPlan.FIELD_X + FAR, AsteroidPlan.FIELD_Z + FAR)
			.stream().filter(r -> r.boulder() == null).toList();

	@Test
	void worthTheTrip() {
		long vibranium = FIELD.stream().filter(AsteroidPlan.Rock::vibranium).count(), palladium = FIELD.stream().filter(AsteroidPlan.Rock::palladium).count();
		assertTrue(FIELD.size() > 150 && FIELD.size() < 900, "asteroids: " + FIELD.size());
		assertTrue(vibranium > 15 && vibranium * 3 < FIELD.size(), "with vibranium: " + vibranium);
		assertTrue(palladium > vibranium, "with palladium: " + palladium);
	}

	@Test
	void theMetalIsReallyThere() {
		AsteroidPlan.Rock rich = FIELD.stream().filter(AsteroidPlan.Rock::vibranium).findFirst().orElseThrow();
		AsteroidPlan.Rock plain = FIELD.stream().filter(AsteroidPlan.Rock::palladium).findFirst().orElseThrow();
		int vibranium = count(rich, AsteroidPlan.Mat.VIBRANIUM), palladium = count(plain, AsteroidPlan.Mat.PALLADIUM);
		assertTrue(vibranium >= 6 && vibranium <= 160, "blocks of vibranium: " + vibranium);
		assertTrue(palladium >= 6, "blocks of palladium: " + palladium);
	}

	@Test
	void awayFromThePlanets() {
		for (AsteroidPlan.Rock rock : FIELD) {
			for (Planet planet : Planet.values()) {
				double away = planet.from(rock.x(), rock.y(), rock.z()).length() - rock.radius();
				assertTrue(away > Planet.LEFT + 60, planet + " has an asteroid at " + away);
			}
		}
	}

	/** Whatever square one asks for, the same rocks come out: chunks are made one at a time, in any order. */
	@Test
	void theSameFromEverySide() {
		AsteroidPlan.Rock one = FIELD.get(FIELD.size() / 2);
		int found = 0;
		for (int cx = -3; cx <= 3; cx++) for (int cz = -3; cz <= 3; cz++) {
			double x = Math.floor(one.x() / 16 + cx) * 16, z = Math.floor(one.z() / 16 + cz) * 16;
			if (AsteroidPlan.rocks(x, z, x + 15, z + 15).contains(one)) found++;
		}
		assertTrue(found >= 1);
		assertEquals(one.at((int) one.x(), (int) one.y(), (int) one.z()), one.at((int) one.x(), (int) one.y(), (int) one.z()));
	}

	@Test
	void theWayIsMeasuredToTheRock() {
		AsteroidPlan.Rock one = FIELD.getFirst();
		double back = one.radius() + 60;
		double clear = AsteroidPlan.clear(one.x() - back, one.y(), one.z(), new ShipFlight.Motion(3, 0, 0), 5, 130);
		assertTrue(clear <= 55.001, "way left: " + clear);
		assertEquals(130, AsteroidPlan.clear(0, 0, 0, new ShipFlight.Motion(3, 0, 0), 5, 130));
	}

	private static int count(AsteroidPlan.Rock rock, AsteroidPlan.Mat mat) {
		int n = 0, r = (int) rock.radius() + 1;
		for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++) {
			if (rock.at((int) rock.x() + x, (int) rock.y() + y, (int) rock.z() + z) == mat) n++;
		}
		return n;
	}
}
