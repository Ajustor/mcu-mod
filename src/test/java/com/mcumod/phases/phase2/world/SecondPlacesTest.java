package com.mcumod.phases.phase2.world;

import static com.mcumod.core.world.Walks.each;
import static com.mcumod.core.world.Walks.near;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.LandSurvey;
import com.mcumod.core.world.Sketch;
import com.mcumod.core.world.Walks;
import com.mcumod.core.world.Walks.Laid;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The places of the second phase on invented lands: one walks to everything there is to see, and nothing hangs in the air. */
class SecondPlacesTest {

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static List<Laid> sanctums() {
		List<Laid> all = new ArrayList<>();
		for (KamarTajPlan.Kind kind : KamarTajPlan.Kind.values()) {
			Consumer<Sketch> drawn = s -> KamarTajPlan.draw(s, kind, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
			all.addAll(Walks.all(kind.name(), new double[] {0, 0.15, -0.3, 0.4}, drawn));
			all.addAll(Walks.real(kind.name(), new LandSurvey.Asked("sanctum", "sanctum", new SanctumFeature()), 14, 2, drawn));
		}
		return all;
	}

	private final List<String> missed = new ArrayList<>();

	private void reached(Laid laid, Set<BlockPos> been, String what, int x, int y, int z) {
		if (!near(been, new BlockPos(x, y, z), 1)) missed.add(what + ", " + laid.name());
	}

	@Test
	void oneWalksAllOverTheSanctum() {
		each(sanctums(), (laid, been) -> {
			reached(laid, been, "the court", 0, 0, 3);
			reached(laid, been, "the library", 0, 4, -14);
			reached(laid, been, "the master", 3, 4, -23);
			boolean small = laid.name().startsWith("RETREAT");
			reached(laid, been, "the relics", 0, small ? 12 : 19, -20);
			reached(laid, been, "the bed of the master", small ? 23 : -4, small ? laid.sketch().feet(21, 3) : 12, small ? 3 : -18);
			reached(laid, been, "the cellar", -6, -2, -24);
			reached(laid, been, "the garden", -20, laid.sketch().feet(-20, 3), 3);
		});
		assertTrue(missed.isEmpty(), String.join("\n", missed));
	}

	@Test
	void nothingHangsInTheAir() {
		List<String> all = new ArrayList<>();
		for (Laid laid : sanctums()) if (!Walks.hanging(laid).isEmpty()) all.add(laid.name() + ": " + Walks.hanging(laid));
		assertTrue(all.isEmpty(), String.join("\n", all));
	}
}
