package com.mcumod.phases.phase1.world;

import static com.mcumod.core.world.Walks.each;
import static com.mcumod.core.world.Walks.near;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Walks;
import com.mcumod.core.world.Walks.Laid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The crater and the church, on invented lands: whatever their kind, one can walk to what they hide, and nothing hangs in the air. */
class FirstPlacesTest {

	/** Not before the game is ready: blocks do not exist until then. */
	private static BlockState mark;

	private static LandSurvey.Asked craters, chapels;
	private final List<String> missed = new ArrayList<>();

	private void check(boolean ok, String what) {
		if (!ok) missed.add(what);
	}

	@AfterEach
	void nothingMissed() {
		assertTrue(missed.isEmpty(), String.join("\n", missed));
	}

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		mark = Blocks.LODESTONE.defaultBlockState();
		craters = new LandSurvey.Asked("mjolnir_crater", "mjolnir_crater", new MjolnirCraterFeature());
		chapels = new LandSurvey.Asked("tesseract_shrine", "tesseract_shrine", new TesseractShrineFeature());
	}

	/** One kind after the other: all of them at once would not fit in memory. */
	private static void all(boolean crater, Consumer<List<Laid>> look) {
		for (int kind = 0; kind < 3; kind++) {
			int which = kind;
			String name = crater ? "crater " + CraterPlan.Kind.values()[kind] : "church " + ChapelPlan.Kind.values()[kind];
			Consumer<Sketch> drawn = s -> {
				if (crater) CraterPlan.draw(s, CraterPlan.Kind.values()[which], mark);
				else ChapelPlan.draw(s, ChapelPlan.Kind.values()[which], mark, part -> Blocks.CHISELED_DEEPSLATE.defaultBlockState());
			};
			look.accept(Walks.all(name, new double[] {0, 0.08, 0.14, 0.3}, drawn));
			look.accept(Walks.real(name, crater ? craters : chapels, 14, 2, drawn));
		}
	}

	@Test
	void oneWalksToTheHammer() {
		all(true, some -> each(some, (laid, been) -> {
			int seen = 0;
			for (int y = -20; y < 10; y++) if (laid.world().at(0, y, 0) == mark) {
				seen++;
				check(near(been, new BlockPos(0, y, 0), 2), "the hammer, " + laid.name());
			}
			assertEquals(1, seen, "one hammer, " + laid.name());
			check(near(been, new BlockPos(18, laid.sketch().feet(18, 18), 18), 2), "the tent, " + laid.name());
			check(near(been, new BlockPos(-20, laid.sketch().feet(-20, 17), 17), 2), "the post, " + laid.name());
		}));
	}

	@Test
	void oneWalksToTheWallThatHidesTheTesseract() {
		all(false, some -> each(some, (laid, been) -> {
			BlockPos hidden = ChapelPlan.tesseract();
			assertEquals(mark, laid.world().at(hidden.getX(), hidden.getY(), hidden.getZ()), laid.name());
			assertTrue(Math.abs(hidden.getX()) <= 9 && Math.abs(hidden.getZ()) <= 9, "where the missions look for it");
			check(near(been, new BlockPos(0, -6, -7), 1), "the wall of the crypt, " + laid.name());
			check(near(been, new BlockPos(0, 2, 2), 2), "the nave, " + laid.name());
			assertTrue(been.stream().noneMatch(pos -> pos.distManhattan(hidden) <= 1), "but not to what is behind it, " + laid.name());
		}));
	}

	@Test
	void nothingHangsInTheAir() {
		List<String> all = new ArrayList<>();
		for (boolean crater : new boolean[] {true, false}) all(crater, some -> some.forEach(laid -> {
			List<String> hanging = Walks.hanging(laid);
			if (!hanging.isEmpty()) all.add(laid.name() + ": " + hanging);
		}));
		assertTrue(all.isEmpty(), String.join("\n", all));
	}
}
