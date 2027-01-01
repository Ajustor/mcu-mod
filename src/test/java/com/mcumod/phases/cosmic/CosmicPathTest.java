package com.mcumod.phases.cosmic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.PathConflicts;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CosmicPathTest {

	private static final String[] WAYS = {CosmicPath.STAR, CosmicPath.DAWN};
	private static List<SkillNode> tree;

	@BeforeAll
	static void grow() {
		if (SkillTree.ofPath(CosmicPath.PATH).isEmpty()) CosmicPath.skillTree();
		tree = SkillTree.ofPath(CosmicPath.PATH);
	}

	private static int points(String branch) {
		return tree.stream().filter(n -> branch == null ? n.branch() == null : branch.equals(n.branch())).mapToInt(n -> n.cost() * n.maxRank()).sum();
	}

	@Test
	void theTrunkAndOneWayFitInTheLevelsAndBothDoNot() {
		int cap = HeroProgress.maxLevel(CosmicPath.PATH);
		assertEquals(points(CosmicPath.STAR), points(CosmicPath.DAWN));
		assertTrue(points(null) + points(CosmicPath.STAR) <= cap);
		assertTrue(points(null) + points(CosmicPath.STAR) + points(CosmicPath.DAWN) > cap);
	}

	@Test
	void everythingOfOneWayCanBeHad() {
		for (String way : WAYS) {
			HeroProgress done = HeroProgress.NEW.addXp(CosmicPath.PATH, 1_000_000).buy(SkillTree.get(way));
			for (int pass = 0; pass < 6; pass++) for (SkillNode node : tree) done = done.buy(node);
			assertEquals(way, done.branch(CosmicPath.PATH));
			for (SkillNode node : tree) assertEquals(node.branch() == null || way.equals(node.branch()) ? node.maxRank() : 0, done.rank(node.id()), node.id());
		}
	}

	@Test
	void oneFliesShootsAndAbsorbsFromTheStart() {
		assertEquals(List.of("cosmic_absorb", "cosmic_flight", "photon_blast"), tree.stream().filter(SkillNode::isInnate).map(SkillNode::id).sorted().toList());
	}

	@Test
	void gammaLeavesNoRoomForIt() {
		assertTrue(PathConflicts.exclude(CosmicPath.PATH, "hulk"));
	}
}
