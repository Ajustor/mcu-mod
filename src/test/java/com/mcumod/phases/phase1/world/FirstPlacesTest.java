package com.mcumod.phases.phase1.world;

import static com.mcumod.core.world.Walks.each;
import static com.mcumod.core.world.Walks.near;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.Walks;
import com.mcumod.core.world.Walks.Laid;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The crater and the church, on invented lands: whatever their kind, one can walk to what they hide, and nothing hangs in the air. */
class FirstPlacesTest {

	/** Not before the game is ready: blocks do not exist until then. */
	private static BlockState mark;

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
		mark = Blocks.LODESTONE.defaultBlockState();
	}

	private static List<Laid> all(boolean crater) {
		List<Laid> all = new ArrayList<>();
		for (int kind = 0; kind < 3; kind++) {
			int which = kind;
			String name = crater ? CraterPlan.Kind.values()[kind].name() : ChapelPlan.Kind.values()[kind].name();
			all.addAll(Walks.all(name, new double[] {0, 0.08, 0.14}, s -> {
				if (crater) CraterPlan.draw(s, CraterPlan.Kind.values()[which], mark);
				else ChapelPlan.draw(s, ChapelPlan.Kind.values()[which], mark, part -> Blocks.CHISELED_DEEPSLATE.defaultBlockState());
			}));
		}
		return all;
	}

	@Test
	void oneWalksToTheHammer() {
		each(all(true), (laid, been) -> {
			int seen = 0;
			for (int y = -20; y < 10; y++) if (laid.world().at(0, y, 0) == mark) {
				seen++;
				assertTrue(near(been, new BlockPos(0, y, 0), 2), "the hammer, " + laid.name());
			}
			assertEquals(1, seen, "one hammer, " + laid.name());
			assertTrue(near(been, new BlockPos(18, laid.sketch().feet(18, 18), 18), 2), "the tent, " + laid.name());
			assertTrue(near(been, new BlockPos(-20, laid.sketch().feet(-20, 17), 17), 2), "the post, " + laid.name());
		});
	}

	@Test
	void oneWalksToTheWallThatHidesTheTesseract() {
		each(all(false), (laid, been) -> {
			BlockPos hidden = ChapelPlan.tesseract();
			assertEquals(mark, laid.world().at(hidden.getX(), hidden.getY(), hidden.getZ()), laid.name());
			assertTrue(Math.abs(hidden.getX()) <= 9 && Math.abs(hidden.getZ()) <= 9, "where the missions look for it");
			assertTrue(near(been, new BlockPos(0, -6, -7), 1), "the wall of the crypt, " + laid.name() + ", got to " + been.stream().filter(pos -> pos.getY() < 1 && Math.abs(pos.getX()) < 6 && Math.abs(pos.getZ()) < 9).toList());
			assertTrue(near(been, new BlockPos(0, 2, 2), 2), "the nave, " + laid.name());
			assertTrue(been.stream().noneMatch(pos -> pos.distManhattan(hidden) <= 1), "but not to what is behind it, " + laid.name());
		});
	}

	@Test
	void nothingHangsInTheAir() {
		List<String> all = new ArrayList<>();
		for (boolean crater : new boolean[] {true, false}) for (Laid laid : all(crater)) {
			List<String> hanging = Walks.hanging(laid);
			if (!hanging.isEmpty()) all.add((crater ? "crater " : "church ") + laid.name() + ": " + hanging);
		}
		assertTrue(all.isEmpty(), String.join("\n", all));
	}
}
