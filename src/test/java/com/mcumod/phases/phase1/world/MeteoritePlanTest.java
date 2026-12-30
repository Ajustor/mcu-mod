package com.mcumod.phases.phase1.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.PlaceChecks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The meteorite, whatever its kind and its land: two ways to its heart and back, as much ore as ever, and nothing in the air. */
class MeteoritePlanTest {

	private interface Look {
		/** @param spots where something may take root */
		void at(MeteoritePlan.Kind kind, PlaceChecks laid, List<BlockPos> spots);
	}

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static void each(Look look) {
		for (MeteoritePlan.Kind kind : MeteoritePlan.Kind.values()) {
			PlaceChecks.onEveryLand(kind.name(), new VibraniumMeteoriteFeature(), s -> MeteoritePlan.draw(s, kind, Blocks.EMERALD_ORE, Blocks.PEARLESCENT_FROGLIGHT), (laid, spots) -> look.at(kind, laid, spots));
		}
	}

	private static void bothWays(PlaceChecks laid, BlockPos heart, String by, Predicate<BlockPos> shut) {
		BlockPos outside = laid.outside();
		Set<BlockPos> in = laid.walked(outside, shut);
		assertTrue(PlaceChecks.near(in, heart, 1), "to the heart by " + by + ", " + laid.name());
		BlockPos there = in.stream().filter(pos -> pos.distManhattan(heart) <= 1).findFirst().orElseThrow();
		assertTrue(laid.walked(there, shut).contains(outside), "and back by " + by + ", " + laid.name());
	}

	@Test
	void oneWalksToTheHeartByTheSplitAndByTheGallery() {
		each((kind, laid, spots) -> {
			int floor = MeteoritePlan.floor(kind);
			BlockPos heart = new BlockPos(3, floor, 5);
			bothWays(laid, heart, "the split", pos -> pos.getX() > 9 && pos.getY() < floor + 4);
			bothWays(laid, heart, "the gallery", pos -> pos.getX() < 6 && pos.getZ() < 4 && pos.getY() > floor + 1 && pos.getY() < 0);
			Set<BlockPos> been = laid.walked(laid.outside(), pos -> false);
			assertTrue(PlaceChecks.near(been, new BlockPos(12, floor, 11), 1), "the chest, " + laid.name());
			assertTrue(PlaceChecks.near(been, new BlockPos(14, floor, 9), 1), "the notebook, " + laid.name());
			for (BlockPos spot : spots) assertTrue(PlaceChecks.near(been, new BlockPos(spot.getX(), laid.sketch().feet(spot.getX(), spot.getZ()), spot.getZ()), 2), "what grows at " + spot + ", " + laid.name());
		});
	}

	@Test
	void thereIsAsMuchToTakeAsThereWas() {
		int[] ores = {0, 0};
		each((kind, laid, spots) -> {
			int ore = laid.count(state -> state.is(Blocks.EMERALD_ORE));
			assertTrue(ore >= 4 && ore <= 6, ore + " ores, " + laid.name());
			ores[0] += ore;
			ores[1]++;
			assertEquals(1, laid.count(state -> state.is(Blocks.CHEST)), "one chest, " + laid.name());
			assertEquals(1, laid.count(state -> state.is(Blocks.LECTERN)), "one notebook, " + laid.name());
			assertTrue(laid.count(state -> state.is(Blocks.CRYING_OBSIDIAN)) <= 49, "no more crying obsidian than the most there was, " + laid.name());
			assertTrue(spots.size() >= 2, "room for the herb, " + laid.name() + ": " + spots);
			for (BlockPos spot : spots) assertTrue(Math.abs(spot.getX()) <= 9 && Math.abs(spot.getZ()) <= 9, "where the missions look for it, " + laid.name() + ": " + spot);
		});
		double mean = ores[0] / (double) ores[1];
		assertTrue(mean > 4.6 && mean < 5.8, "5.3 a meteorite before, " + mean + " now");
	}

	@Test
	void nothingHangsInTheAir() {
		List<String> all = new ArrayList<>();
		each((kind, laid, spots) -> {
			List<String> hanging = laid.hanging(List.of(), state -> false);
			if (!hanging.isEmpty()) all.add(laid.name() + ": " + hanging);
		});
		assertTrue(all.isEmpty(), String.join("\n", all));
	}
}
