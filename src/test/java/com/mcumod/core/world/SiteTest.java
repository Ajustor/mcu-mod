package com.mcumod.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.phases.phase1.world.MjolnirCraterFeature;
import com.mcumod.phases.phase1.world.TesseractShrineFeature;
import com.mcumod.phases.phase1.world.VibraniumMeteoriteFeature;
import com.mcumod.phases.phase2.world.DarkMonolithFeature;
import com.mcumod.phases.phase2.world.HydraBaseFeature;
import com.mcumod.phases.phase2.world.MoragVaultFeature;
import com.mcumod.phases.phase2.world.SanctumFeature;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Where a place ends up around the spot drawn for it, on the land of real worlds. */
class SiteTest {

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** Powers and missions wait there: the land may not make them rarer than what was drawn. */
	@Test
	void nearlyAllThatIsDrawnFindsItsLand() {
		for (LandSurvey.Asked asked : List.of(new LandSurvey.Asked("mjolnir_crater", "mjolnir_crater", new MjolnirCraterFeature()), new LandSurvey.Asked("tesseract_shrine", "tesseract_shrine", new TesseractShrineFeature()),
				new LandSurvey.Asked("sanctum", "sanctum", new SanctumFeature()), new LandSurvey.Asked("vibranium_meteorite", "vibranium_meteorite", new VibraniumMeteoriteFeature()),
				new LandSurvey.Asked("dark_monolith", "dark_monolith", new DarkMonolithFeature()), new LandSurvey.Asked("hydra_base", "hydra_base", new HydraBaseFeature()), new LandSurvey.Asked("morag_vault", "morag_vault", new MoragVaultFeature()))) {
			for (long seed : LandSurvey.SEEDS) {
				LandSurvey.Answer answer = new LandSurvey(seed).ask(asked, 40);
				assertTrue(answer.share() <= 0.25, answer.name() + " in " + seed + ": " + answer.refused() + " of " + answer.drawn() + " refused");
				// Each height is slow to ask for.
				assertTrue(answer.heights() < 45, answer.name() + " in " + seed + ": " + answer.heights() + " heights each time");
			}
		}
	}

	private static Site.Land land(Ground.Heights heights, Ground.Heights floor) {
		return new Site.Land() {
			@Override
			public int top(int x, int z) {
				return heights.at(x, z);
			}

			@Override
			public int floor(int x, int z) {
				return floor.at(x, z);
			}

			@Override
			public double about(int x, int z) {
				return floor.at(x, z) + 1.4;
			}

			@Override
			public boolean belongs(int x, int y, int z) {
				return true;
			}

			@Override
			public int sea() {
				return 63;
			}
		};
	}

	private static Site.Spot find(Ground.Heights heights) {
		return Site.find(new TesseractShrineFeature(), land((x, z) -> Math.max(63, heights.at(x, z)), heights), 5, 8, 8);
	}

	@Test
	void itStaysWhereItWasDrawnIfItCan() {
		assertEquals(new Site.Spot(8, 8, 70), find((x, z) -> 70));
	}

	@Test
	void itLeavesTheWaterAndTheCliff() {
		Site.Spot shore = find((x, z) -> x < 20 ? 50 : 70);
		assertTrue(shore != null && shore.x() >= 40 && shore.x() <= 8 + Site.FAR && shore.base() == 70, "the shore, " + shore);
		Site.Spot cliff = find((x, z) -> z < 12 ? 110 : 70);
		assertTrue(cliff != null && Math.abs(cliff.z() - 12) > 20 && Math.abs(cliff.z() - 8) <= Site.FAR, "the cliff, " + cliff);
		assertEquals(shore, find((x, z) -> x < 20 ? 50 : 70), "the same each time");
	}

	@Test
	void itGivesUpWhereNothingWouldHold() {
		assertEquals(null, find((x, z) -> 40));
		assertEquals(null, find((x, z) -> 80 + x));
	}

	@Test
	void twoOfThemNeverTouch() {
		int wide = Ground.REACH * 2 + 1;
		for (String name : List.of("mjolnir_crater", "tesseract_shrine", "sanctum", "morag_vault")) {
			var placement = LandSurvey.read("data/mcu/worldgen/structure_set/" + name + ".json").getAsJsonObject("placement");
			var structure = LandSurvey.read("data/mcu/worldgen/structure/" + name + ".json");
			int spacing = placement.get("spacing").getAsInt(), separation = placement.get("separation").getAsInt();
			assertEquals(spacing, structure.get("spacing").getAsInt(), name);
			assertEquals(separation, structure.get("separation").getAsInt(), name);
			for (int square = -2; square <= 2; square++) {
				Site.Room one = Site.Room.of(new ChunkPos(square * spacing, 0), spacing, separation), last = Site.Room.of(new ChunkPos(square * spacing + spacing - separation - 1, 0), spacing, separation), next = Site.Room.of(new ChunkPos((square + 1) * spacing, 0), spacing, separation);
				assertEquals(one, last, "the same for all that may be drawn in a square");
				assertTrue(next.x0() - one.x1() >= wide, name + ": " + (next.x0() - one.x1()));
				assertTrue(one.holds((square * spacing) * 16 + 8, 8) && one.holds((square * spacing + spacing - separation - 1) * 16 + 8, 8), "the spot itself is always allowed");
			}
		}
	}

	/** The mouth of a cave is no reason to build a hill. */
	@Test
	void aHoleIsNotTheLand() {
		Ground holed = Ground.measure((x, z) -> x == 8 && z == 4 ? -30 : x / 8, Ground.Cover.GRASS).mended();
		assertTrue(holed.at(8, 4) >= 0, "mended");
		assertEquals(3, holed.at(24, 4), "the rest is as it was");
	}
}
