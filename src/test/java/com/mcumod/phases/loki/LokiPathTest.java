package com.mcumod.phases.loki;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Mastery;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class LokiPathTest {

	private static List<SkillNode> tree;

	@BeforeAll
	static void grow() {
		if (SkillTree.ofPath(LokiPath.PATH).isEmpty()) LokiPath.skillTree();
		tree = SkillTree.ofPath(LokiPath.PATH);
	}

	private static int points(String branch) {
		return tree.stream().filter(n -> branch == null ? n.branch() == null : branch.equals(n.branch())).mapToInt(n -> n.cost() * n.maxRank()).sum();
	}

	@Test
	void theTrunkAndOneWayFitInTheLevelsAndBothDoNot() {
		int cap = HeroProgress.maxLevel(LokiPath.PATH);
		assertEquals(points(LokiPath.TRICKSTER), points(LokiPath.CONQUEROR), "both ways take as many");
		assertTrue(points(null) + points(LokiPath.TRICKSTER) <= cap);
		assertTrue(points(null) + points(LokiPath.TRICKSTER) + points(LokiPath.CONQUEROR) > cap);
	}

	@Test
	void everythingOfOneWayCanBeHad() {
		for (String way : new String[]{LokiPath.TRICKSTER, LokiPath.CONQUEROR}) {
			String other = way.equals(LokiPath.TRICKSTER) ? LokiPath.CONQUEROR : LokiPath.TRICKSTER;
			HeroProgress done = HeroProgress.NEW.addXp(LokiPath.PATH, 1_000_000).buy(SkillTree.get(way));
			for (int pass = 0; pass < 6; pass++) for (SkillNode node : tree) done = done.buy(node);
			assertEquals(way, done.branch(LokiPath.PATH));
			for (SkillNode node : tree) assertEquals(other.equals(node.branch()) ? 0 : node.maxRank(), done.rank(node.id()), node.id());
		}
	}

	/** Bolt, double and daggers are there from the first minute, and the first point buys what makes one vanish. */
	@Test
	void whatIsThereAtOnce() {
		assertEquals(List.of("green_bolt", "twin_daggers", "walking_double"), tree.stream().filter(SkillNode::isInnate).map(SkillNode::id).sorted().toList());
		SkillNode vanish = SkillTree.get(LokiPath.VANISH.path());
		assertEquals(2, vanish.requiredLevel());
		assertEquals(1, vanish.cost());
	}

	@Test
	void theWaysAreThoseOfTheOtherHeroes() {
		for (String way : new String[]{LokiPath.TRICKSTER, LokiPath.CONQUEROR}) {
			assertEquals(List.of(8, 12, 14, 20), tree.stream().filter(n -> way.equals(n.branch())).map(SkillNode::requiredLevel).sorted().toList());
		}
	}

	@Test
	void whatWasLearntIsMastered() {
		assertTrue(Mastery.charge(LokiPath.PATH, 20) > 0);
	}
}
