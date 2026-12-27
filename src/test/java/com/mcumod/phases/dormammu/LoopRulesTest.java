package com.mcumod.phases.dormammu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.dormammu.LoopRules.Beat;
import com.mcumod.phases.dormammu.LoopRules.Kind;
import com.mcumod.phases.dormammu.LoopRules.Phase;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What repeats has to repeat exactly, and nobody may be held in it for ever. */
class LoopRulesTest {

	private static final int SEEDS = 200;

	@Test
	void theSameNumberGivesTheSameLoop() {
		for (long seed = 0; seed < SEEDS; seed++) {
			List<Beat> one = LoopRules.script(seed);
			assertEquals(one, LoopRules.script(seed));
			for (int i = 1; i < one.size(); i++) {
				assertTrue(one.get(i).kind() != one.get(i - 1).kind(), "twice the same in a row, seed " + seed);
				assertTrue(one.get(i).at() >= one.get(i - 1).over(), "two at once, seed " + seed);
			}
			assertTrue(one.getLast().over() <= LoopRules.LENGTH - LoopRules.CLOSES, "seed " + seed);
		}
	}

	/** Every blow leaves somewhere to stand, or can be jumped over. */
	@Test
	void everyBlowCanBeAvoided() {
		for (long seed = 0; seed < SEEDS; seed++) for (Beat beat : LoopRules.script(seed)) {
			if (beat.kind() == Kind.GAZE) {
				for (int tick = beat.burnsAt(); tick < beat.over(); tick++) assertFalse(beat.hits(tick, 0, LoopRules.GAZE_HIGH + 0.05, 0));
				continue;
			}
			int safe = 0;
			for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) if (Math.hypot(x, z) < LoopRules.RADIUS && !beat.strikes(x, z)) safe++;
			assertTrue(safe > 80, beat + " leaves " + safe);
		}
	}

	/** Nothing burns before it was shown for long enough to walk away from it. */
	@Test
	void everyBlowIsAnnounced() {
		for (Beat beat : LoopRules.script(5)) {
			assertTrue(beat.burnsAt() - beat.at() >= 36);
			for (int x = -18; x <= 18; x += 3) for (int z = -18; z <= 18; z += 3) assertFalse(beat.hits(beat.burnsAt() - 1, x, 0, z));
		}
	}

	@Test
	void theKnotsStandApartOnTheIslet() {
		for (long seed = 0; seed < SEEDS; seed++) for (int i = 0; i < LoopRules.NODES; i++) {
			double[] one = LoopRules.node(seed, i);
			assertTrue(Math.hypot(one[0], one[1]) < LoopRules.RADIUS - 2);
			assertTrue(LoopRules.touches(seed, i, one[0], 0, one[1]));
			for (int j = 0; j < i; j++) {
				double[] other = LoopRules.node(seed, j);
				assertTrue(Math.hypot(one[0] - other[0], one[1] - other[1]) > LoopRules.TOUCH * 2 + 2, "seed " + seed);
			}
		}
		for (int i = 0; i < LoopRules.NODES; i++) assertTrue(LoopRules.LENGTH - LoopRules.shows(i) > 100, "no time left for " + i);
	}

	/** Whoever only ever dies gets through as well, and nobody does at once. */
	@Test
	void itAlwaysEnds() {
		int weary = 0, loops = 0;
		while (!LoopRules.gives(weary, loops)) {
			weary += LoopRules.loopTires(0);
			assertTrue(++loops <= LoopRules.most());
		}
		assertEquals(LoopRules.most(), loops);
		weary = loops = 0;
		while (!LoopRules.gives(weary, loops)) {
			weary += LoopRules.loopTires(LoopRules.LENGTH) + LoopRules.NODES * LoopRules.nodeTires();
			loops++;
		}
		assertTrue(loops >= LoopRules.FEWEST && loops < 6, "" + loops);
	}

	@Test
	void anUnknownPhaseHoldsNobody() {
		assertEquals(Phase.GONE, Phase.of("something newer"));
		for (Phase phase : Phase.values()) assertEquals(phase, Phase.of(phase.name()));
	}
}
