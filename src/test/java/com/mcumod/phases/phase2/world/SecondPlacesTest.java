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
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

	/** @param field what stands for the light in the door of the Orb */
	private static void vaults(BlockState field, Consumer<List<Laid>> look) {
		LandSurvey.Asked asked = new LandSurvey.Asked("morag_vault", "morag_vault", new MoragVaultFeature());
		for (MoragPlan.Kind kind : MoragPlan.Kind.values()) {
			Consumer<Sketch> drawn = s -> {
				s.sea(0);
				MoragPlan.draw(s, kind, field, Blocks.LODESTONE.defaultBlockState());
			};
			look.accept(Walks.all(kind.name(), new double[] {0, 0.12, -0.25}, drawn));
			look.accept(Walks.real(kind.name(), asked, 14, 2, drawn));
		}
	}

	@Test
	void onlyTheLightShutsTheRoomOfTheOrb() {
		vaults(Blocks.OBSIDIAN.defaultBlockState(), some -> each(some, (laid, been) -> {
			reached(laid, been, "the stone that puts the light out", 7, 0, -6);
			reached(laid, been, "those who did not find it", -7, 0, -8);
			reached(laid, been, "the choir", 0, 8, -6);
			reached(laid, been, "the den behind the waterfall", -15, 0, -6);
			if (near(been, new BlockPos(0, 0, -15), 2)) missed.add("one goes around the light, " + laid.name());
			lit(laid);
		}));
		vaults(Blocks.AIR.defaultBlockState(), some -> each(some, (laid, been) -> {
			reached(laid, been, "the Orb", 0, 1, -17);
			reached(laid, been, "the stone within", 2, 0, -13);
		}));
		assertTrue(missed.isEmpty(), String.join("\n", missed));
	}

	/** The light goes from both stones to the whole field, through less than what it can go through. */
	private void lit(Laid laid) {
		List<BlockPos> net = new ArrayList<>(List.of(new BlockPos(7, -1, -6)));
		for (int i = 0; i < net.size(); i++) for (Direction way : Direction.values()) {
			BlockPos next = net.get(i).relative(way);
			BlockState there = laid.world().at(next.getX(), next.getY(), next.getZ());
			if (there != null && (there.is(Blocks.LODESTONE) || there.is(Blocks.OBSIDIAN)) && !net.contains(next)) net.add(next);
		}
		if (net.size() > 300 || net.stream().filter(at -> laid.world().at(at.getX(), at.getY(), at.getZ()).is(Blocks.OBSIDIAN)).count() != 25 || !net.contains(new BlockPos(2, -1, -13))) missed.add("the light goes through " + net.size() + ", " + laid.name());
	}

	@Test
	void nothingHangsInTheAir() {
		List<String> all = new ArrayList<>();
		vaults(Blocks.OBSIDIAN.defaultBlockState(), some -> some.forEach(laid -> {
			if (!Walks.hanging(laid).isEmpty()) all.add(laid.name() + ": " + Walks.hanging(laid));
		}));
		for (Laid laid : sanctums()) if (!Walks.hanging(laid).isEmpty()) all.add(laid.name() + ": " + Walks.hanging(laid));
		assertTrue(all.isEmpty(), String.join("\n", all));
	}
}
