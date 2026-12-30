package com.mcumod.phases.phase2.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.world.PlaceChecks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The monolith, whatever its kind and its land: a way down to the Aether and back, and only what it holds up is in the air. */
class MonolithPlanTest {

	@BeforeAll
	static void game() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static void each(BiConsumer<PlaceChecks, MonolithPlan.Held> look) {
		// One walks through its light, as through nothing.
		BlockState light = Blocks.STRUCTURE_VOID.defaultBlockState();
		for (MonolithPlan.Kind kind : MonolithPlan.Kind.values()) PlaceChecks.onEveryLand(kind.name(), new DarkMonolithFeature(), s -> MonolithPlan.draw(s, kind, Blocks.OCHRE_FROGLIGHT, light, Blocks.BEACON.defaultBlockState()), look);
	}

	@Test
	void oneWalksDownToTheAetherAndBack() {
		each((laid, held) -> {
			BlockPos outside = laid.outside(), before = new BlockPos(MonolithPlan.MIDDLE, MonolithPlan.FLOOR, 2);
			Set<BlockPos> been = laid.walked(outside, pos -> false);
			assertTrue(been.contains(before), "to the altar, " + laid.name());
			assertTrue(laid.walked(before, pos -> false).contains(outside), "and back, " + laid.name());
			assertTrue(PlaceChecks.near(been, new BlockPos(MonolithPlan.MIDDLE, 0, 0), 3), "between the two halves, " + laid.name());
			// Nobody burns on the way down.
			Set<BlockPos> cold = laid.walked(outside, pos -> laid.world().at(pos.getX(), pos.getY() - 1, pos.getZ()) != null && laid.world().at(pos.getX(), pos.getY() - 1, pos.getZ()).is(Blocks.MAGMA_BLOCK));
			assertTrue(cold.contains(before), "without a step on what burns, " + laid.name());
		});
	}

	@Test
	void thereIsAsMuchToTakeAsThereWas() {
		each((laid, held) -> {
			assertEquals(1, laid.count(state -> state.is(Blocks.CHEST)), "one chest, " + laid.name());
			assertTrue(laid.world().at(MonolithPlan.MIDDLE, MonolithPlan.FLOOR + 1, 0).is(Blocks.CHEST), "where the missions look for it, " + laid.name());
			int black = laid.count(state -> state.is(Blocks.OBSIDIAN)), weeping = laid.count(state -> state.is(Blocks.CRYING_OBSIDIAN)), red = laid.count(state -> state.is(Blocks.REDSTONE_BLOCK));
			assertTrue(black + weeping >= 35 && black + weeping <= 60, black + " and " + weeping + " obsidian, " + laid.name());
			assertTrue(red >= 5 && red <= 9, red + " blocks of redstone, " + laid.name());
			assertTrue(laid.count(state -> state.is(Blocks.MAGMA_BLOCK)) >= 2, "what is seen from the ground, " + laid.name());
		});
	}

	@Test
	void onlyWhatTheAetherHoldsIsInTheAir() {
		List<String> all = new ArrayList<>();
		each((laid, held) -> {
			List<String> hanging = laid.hanging(held.floating(), state -> state.is(Blocks.STRUCTURE_VOID) || state.is(Blocks.BEACON));
			if (!hanging.isEmpty()) all.add(laid.name() + ": " + hanging);
		});
		assertTrue(all.isEmpty(), String.join("\n", all));
	}

	@Test
	void theStonesThatMoveAreFewAndMeetNothing() {
		each((laid, held) -> {
			Set<Integer> groups = new HashSet<>();
			for (AetherLightBlockEntity.Stone stone : held.adrift()) {
				groups.add(stone.group());
				BlockPos at = held.heart().offset(stone.at());
				assertTrue(at.getY() > 3, "over whoever goes by, " + laid.name());
				assertTrue(held.adrift().stream().noneMatch(other -> other.group() != stone.group() && other.at().getX() == stone.at().getX() && other.at().getZ() == stone.at().getZ() && Math.abs(other.at().getY() - stone.at().getY()) < 3), "no two of them meet, " + laid.name());
				for (int up = -1; up <= 1; up++) assertTrue(laid.world().at(at.getX(), at.getY() + up, at.getZ()) == null, "nothing on its way at " + at + ", " + laid.name());
			}
			assertTrue(groups.size() >= 2 && groups.size() <= 7 && held.adrift().size() <= 60, groups.size() + " stones, " + held.adrift().size() + " blocks, " + laid.name());
		});
	}

	/** They fall with the light: something to see, and not a rain. */
	@Test
	void onlyTheBrokenOneHasItsTopInTheAir() {
		each((laid, held) -> {
			long hung = held.floating().stream().filter(at -> laid.sketch().get(at.getX(), at.getY(), at.getZ()) != null).count();
			if (laid.name().startsWith("BROKEN")) assertTrue(hung > 20 && hung < 400, hung + " blocks, " + laid.name());
			else assertEquals(0, hung, laid.name());
		});
	}
}
