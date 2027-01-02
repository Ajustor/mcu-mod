package com.mcumod.phases.stark.craft;

import static org.junit.jupiter.api.Assertions.*;

import com.mcumod.phases.stark.craft.CraftPlan.Need;
import com.mcumod.phases.stark.craft.CraftPlan.Step;
import com.mcumod.phases.stark.craft.CraftPlan.Way;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CraftPlanTest {

	private final Map<String, List<Way<String, String>>> ways = new HashMap<>();

	private void way(String how, String makes, int count, Object... needs) {
		List<Need<String>> all = new ArrayList<>();
		for (int i = 0; i < needs.length; i += 2) all.add(new Need<>(List.of(((String) needs[i]).split("\\|")), (int) needs[i + 1]));
		ways.computeIfAbsent(makes, key -> new ArrayList<>()).add(new Way<>(how, all, makes, count));
	}

	private void game() {
		way("table", "oak", 4, "oak log", 1);
		way("table", "birch", 4, "birch log", 1);
		way("furnace", "iron", 1, "raw iron|iron ore", 1);
		way("table", "iron", 9, "iron block", 1);
		way("table", "iron", 1, "nugget", 9);
		way("table", "iron block", 1, "iron", 9);
		way("table", "nugget", 9, "iron", 1);
		way("table", "piston", 1, "oak|birch", 3, "cobble", 4, "iron", 1, "redstone", 1);
		way("table", "cake", 1, "milk", 3, "sugar", 2, "egg", 1, "wheat", 3);
	}

	private static String leaves(String thing) {
		return thing.equals("milk") ? "bucket" : null;
	}

	private CraftPlan<String, String> plan(String wanted, int count, Map<String, Long> stock) {
		CraftPlan<String, String> plan = CraftPlan.of(wanted, count, stock, one -> ways.getOrDefault(one, List.of()), CraftPlanTest::leaves);
		if (plan.isPossible()) play(plan, wanted, count, stock);
		else assertTrue(plan.steps().isEmpty() && plan.taken().isEmpty());
		return plan;
	}

	/** Does every step in its turn: nothing may be taken that is not there. */
	private static void play(CraftPlan<String, String> plan, String wanted, int count, Map<String, Long> stock) {
		Map<String, Long> now = new HashMap<>(stock);
		for (Step<String, String> step : plan.steps()) {
			for (int i = 0; i < step.given().size(); i++) {
				Need<String> need = step.way().needs().get(i);
				String given = step.given().get(i);
				assertTrue(need.options().contains(given));
				long much = (long) need.count() * step.times();
				assertTrue(now.merge(given, -much, Long::sum) >= 0, () -> given + " in " + plan);
				if (leaves(given) != null) now.merge(leaves(given), much, Long::sum);
			}
			now.merge(step.way().makes(), (long) step.way().count() * step.times(), Long::sum);
		}
		assertTrue(now.getOrDefault(wanted, 0L) >= stock.getOrDefault(wanted, 0L) + count, () -> "not enough: " + plan);
		plan.taken().forEach((thing, much) -> assertEquals(stock.get(thing) - much, now.get(thing)));
	}

	@Test
	void oneCraftAfterAnother() {
		game();
		CraftPlan<String, String> plan = plan("piston", 16, Map.of("oak log", 12L, "cobble", 64L, "raw iron", 16L, "redstone", 20L));
		assertTrue(plan.isPossible());
		assertEquals(List.of("oak", "iron", "piston"), plan.steps().stream().map(step -> step.way().makes()).toList());
		assertEquals(Map.of("oak log", 12L, "cobble", 64L, "raw iron", 16L, "redstone", 16L), plan.taken());
	}

	@Test
	void whatIsThereComesFirst() {
		game();
		CraftPlan<String, String> plan = plan("piston", 1, Map.of("oak", 3L, "oak log", 9L, "cobble", 4L, "iron", 1L, "raw iron", 5L, "redstone", 1L));
		assertEquals(1, plan.steps().size());
	}

	@Test
	void severalKindsOfTheSame() {
		game();
		assertTrue(plan("piston", 4, Map.of("oak", 6L, "birch", 6L, "cobble", 64L, "iron", 9L, "redstone", 9L)).isPossible());
		assertTrue(plan("piston", 4, Map.of("oak", 4L, "birch log", 9L, "cobble", 64L, "iron", 9L, "redstone", 9L)).isPossible());
		assertTrue(plan("iron", 5, Map.of("raw iron", 2L, "iron ore", 3L)).isPossible());
	}

	@Test
	void itSaysWhatIsMissing() {
		game();
		assertEquals(Map.of("iron", 14L, "redstone", 16L), plan("piston", 16, Map.of("oak log", 12L, "cobble", 64L, "iron", 2L)).lacks());
		assertEquals(Map.of("unknown", 3L), plan("unknown", 3, Map.of("iron", 2L)).lacks());
		assertFalse(plan("piston", 1, Map.of()).lacks().containsKey("piston"), "the thing itself says nothing");
	}

	@Test
	void howManyItCanMake() {
		game();
		Map<String, Long> stock = Map.of("oak log", 64L, "cobble", 64L, "iron", 9L, "redstone", 64L);
		assertEquals(9, CraftPlan.most("piston", 16, stock, one -> ways.getOrDefault(one, List.of()), CraftPlanTest::leaves));
		assertEquals(5, CraftPlan.most("piston", 5, stock, one -> ways.getOrDefault(one, List.of()), CraftPlanTest::leaves));
		assertEquals(0, CraftPlan.most("cake", 5, stock, one -> ways.getOrDefault(one, List.of()), CraftPlanTest::leaves));
	}

	@Test
	void neverRoundInCircles() {
		game();
		assertFalse(plan("iron", 1, Map.of("nugget", 8L)).isPossible());
		assertTrue(plan("iron", 10, Map.of("iron block", 2L)).isPossible());
		assertTrue(plan("nugget", 20, Map.of("iron block", 1L)).isPossible());
		assertTrue(plan("iron block", 1, Map.of("nugget", 81L)).isPossible());
	}

	@Test
	void whatIsLeftOfAnIngredientComesBack() {
		game();
		CraftPlan<String, String> plan = plan("cake", 1, Map.of("milk", 3L, "sugar", 2L, "egg", 1L, "wheat", 3L));
		assertEquals(3L, plan.taken().get("milk"));
		way("table", "milk", 1, "bucket", 1, "powder", 1);
		assertTrue(plan("cake", 2, Map.of("milk", 3L, "powder", 3L, "sugar", 4L, "egg", 2L, "wheat", 6L)).isPossible(), "the buckets of the first serve for the second");
	}

	/** What the stock had of the thing itself is not what was asked for. */
	@Test
	void thoseAlreadyThereDoNotCount() {
		game();
		assertFalse(plan("piston", 1, Map.of("piston", 64L)).isPossible());
	}

	@Test
	void itGivesUpInTime() {
		for (int i = 0; i < 40; i++) for (int j = 0; j < 4; j++) way("x", "t" + i, 1, "t" + (i + 1 + j) + "|t" + (i + 2 + j), 2, "t" + (i + 3 + j), 1);
		assertTimeoutPreemptively(Duration.ofSeconds(2), () -> assertFalse(plan("t0", 64, Map.of("t5", 3L)).isPossible()));
	}

	/** However many counts it tries, they share what one search may cost. */
	@Test
	void howManyCostsNoMoreThanOneSearch() {
		for (int i = 0; i < 40; i++) for (int j = 0; j < 4; j++) way("x", "t" + i, 1, "t" + (i + 1 + j) + "|t" + (i + 2 + j), 2, "t" + (i + 3 + j), 1);
		int[] looked = {0};
		assertEquals(0, CraftPlan.most("t0", 9999, Map.of("t5", 3L), one -> {
			looked[0]++;
			return ways.getOrDefault(one, List.of());
		}, CraftPlanTest::leaves));
		assertTrue(looked[0] <= CraftPlan.PATIENCE, looked[0] + " looks");
	}

	@Test
	void howManyIsStillRight() {
		game();
		assertEquals(5, CraftPlan.most("piston", 9999, Map.of("oak log", 4L, "cobble", 64L, "raw iron", 9L, "redstone", 64L), one -> ways.getOrDefault(one, List.of()), CraftPlanTest::leaves));
	}
}
