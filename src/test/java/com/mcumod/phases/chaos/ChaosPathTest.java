package com.mcumod.phases.chaos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Mastery;
import com.mcumod.core.progression.PathConflicts;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ChaosPathTest {

	private static final String[] WAYS = {ChaosPath.SCARLET, ChaosPath.WARDEN};
	private static List<SkillNode> tree;

	@BeforeAll
	static void grow() {
		if (SkillTree.ofPath(ChaosPath.PATH).isEmpty()) ChaosPath.skillTree();
		tree = SkillTree.ofPath(ChaosPath.PATH);
	}

	private static int points(String branch) {
		return tree.stream().filter(n -> branch == null ? n.branch() == null : branch.equals(n.branch())).mapToInt(n -> n.cost() * n.maxRank()).sum();
	}

	@Test
	void theTrunkAndOneWayFitInTheLevelsAndBothDoNot() {
		int cap = HeroProgress.maxLevel(ChaosPath.PATH);
		assertEquals(points(ChaosPath.SCARLET), points(ChaosPath.WARDEN), "both ways take as many");
		assertTrue(points(null) + points(ChaosPath.SCARLET) <= cap);
		assertTrue(points(null) + points(ChaosPath.SCARLET) + points(ChaosPath.WARDEN) > cap);
	}

	@Test
	void everythingOfOneWayCanBeHad() {
		for (String way : WAYS) {
			HeroProgress done = HeroProgress.NEW.addXp(ChaosPath.PATH, 1_000_000).buy(SkillTree.get(way));
			for (int pass = 0; pass < 6; pass++) for (SkillNode node : tree) done = done.buy(node);
			assertEquals(way, done.branch(ChaosPath.PATH));
			for (SkillNode node : tree) assertEquals(node.branch() == null || way.equals(node.branch()) ? node.maxRank() : 0, done.rank(node.id()), node.id());
		}
	}

	@Test
	void whatIsThereAtOnce() {
		assertEquals(List.of("chaos_bolt", "chaos_grasp", "scarlet_glide"), tree.stream().filter(SkillNode::isInnate).map(SkillNode::id).sorted().toList());
		assertEquals(2, SkillTree.get(ChaosPath.SHIELD.path()).requiredLevel());
	}

	@Test
	void theWaysAreThoseOfTheOtherHeroes() {
		for (String way : WAYS) assertEquals(List.of(8, 12, 14, 20), tree.stream().filter(n -> way.equals(n.branch())).map(SkillNode::requiredLevel).sorted().toList());
	}

	@Test
	void itGoesWithAllButTheHulk() {
		assertEquals(List.of("hulk"), PathConflicts.between(List.of("iron_man", "soldier", "thor", "hulk", "mystic", "agent", "panther", "spider", "ant_man", "loki", "octopus", "falcon"), ChaosPath.PATH));
		assertTrue(Mastery.charge(ChaosPath.PATH, 20) > 0);
	}

	@Test
	void aPlayerTakesHalfAndIsSoonPutDown() {
		assertEquals(5, ChaosRules.against(10, true));
		assertEquals(10, ChaosRules.against(10, false));
		assertEquals(ChaosRules.HOLDS_PLAYER, ChaosRules.holds(3, true));
		assertEquals(160, ChaosRules.holds(3, false));
	}

	@Test
	void chaosMakesAScarletWitchStrongerAndAGuardianIsGentler() {
		assertEquals(1, ChaosRules.temper(false, false, 1));
		assertEquals(1.1, ChaosRules.temper(true, false, 0), 1e-9);
		assertEquals(1.6, ChaosRules.temper(true, false, 1), 1e-9);
		assertEquals(1.6, ChaosRules.temper(true, false, 4), 1e-9);
		assertEquals(0.85, ChaosRules.temper(false, true, 1), 1e-9);
	}

	@Test
	void halfOfThemTurnOnTheOthersAndOneAloneRuns() {
		assertFalse(ChaosRules.turns(0, 1));
		assertTrue(ChaosRules.turns(0, 2));
		assertFalse(ChaosRules.turns(1, 2));
		assertTrue(ChaosRules.turns(2, 3));
	}

	/** It can be survived unhurt and without armour; whoever comes in with half of their life cannot. */
	@Test
	void theSceptreNearlyKills() {
		float pain = 0;
		for (int tick = 1; tick <= 200; tick++) if (ChaosRules.hurts(tick)) pain += ChaosRules.PAIN;
		assertTrue(pain < 18 && pain > 10, "" + pain);
	}

	/** What the game does to a speed once it has moved somebody by it. */
	private static double[] air(double[] v) {
		return new double[]{v[0] * 0.91, (v[1] - 0.08) * 0.98, v[2] * 0.91};
	}

	@Test
	void oneSinksSlowlyAndNeverClimbs() {
		double[] v = {0, -1.5, 0};
		for (int i = 0; i < 60; i++) {
			double[] left = air(v);
			v = ChaosRules.glide(left[0], left[1], left[2], 0, 1, false);
		}
		assertEquals(-ChaosRules.SINKS, v[1], 0.01);
		assertEquals(ChaosRules.PACE, v[2], 0.01);
		double up = ChaosRules.glide(0, (0.4 - 0.08) * 0.98, 0, 0, 0, false)[1];
		assertTrue(up < 0.4, "a leap dies away");
		for (int i = 0; i < 40; i++) {
			double[] left = air(v);
			v = ChaosRules.glide(left[0], left[1], left[2], 0, 0, true);
		}
		assertEquals(-ChaosRules.DIVES, v[1], 0.01);
		assertEquals(0, v[2], 0.01);
	}

	@Test
	void aStrongBlowCostsMoreAndNoneMoreThanAll() {
		assertTrue(ChaosRules.shieldCost(4) < ChaosRules.shieldCost(12));
		assertTrue(ChaosRules.shieldCost(10_000) <= 120);
	}
}
