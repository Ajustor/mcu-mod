package com.mcumod.phases.octopus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.PathConflicts;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.progression.SkillTree;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What there is to learn, how far one gets with it, and what it does not go with. */
class OctopusPathTest {

	@BeforeAll
	static void tree() {
		if (SkillTree.get(Octopus.WARD) == null) Octopus.skills();
	}

	private static HeroProgress learn(String way) {
		int level = HeroPath.byId(Octopus.PATH).maxLevel();
		HeroProgress progress = HeroProgress.NEW.addXp(Octopus.PATH, 10_000_000);
		assertEquals(level, progress.level(Octopus.PATH));
		for (int pass = 0; pass < 4; pass++) for (SkillNode node : SkillTree.ofPath(Octopus.PATH)) if (node.branch() == null || node.branch().equals(way)) progress = progress.buy(node);
		return progress;
	}

	@Test
	void theTrunkAndOneWayFitInTheLevels() {
		for (String way : List.of(Octopus.ENGINEER, Octopus.STEEL)) {
			HeroProgress progress = learn(way);
			for (SkillNode node : SkillTree.ofPath(Octopus.PATH)) {
				if (node.branch() == null || node.branch().equals(way)) assertEquals(node.maxRank(), progress.rank(node.id()), node.id());
				else assertFalse(progress.canBuy(node), node.id() + " is of the other way");
			}
			assertEquals(LiftRules.RANKS, progress.rank(Octopus.LONG));
		}
	}

	@Test
	void theBranchesCostWhatOthersDo() {
		for (String way : List.of(Octopus.ENGINEER, Octopus.STEEL)) {
			List<SkillNode> branch = SkillTree.ofPath(Octopus.PATH).stream().filter(node -> way.equals(node.branch())).toList();
			assertEquals(4, branch.size());
			assertEquals(12, branch.stream().mapToInt(node -> node.cost() * node.maxRank()).sum());
			assertEquals(List.of(8, 12, 14, 20), branch.stream().map(SkillNode::requiredLevel).sorted().toList());
		}
	}

	@Test
	void eachHasItsPlaceOnTheMapAndTheirInstinctsAreThereFromTheStart() {
		Set<List<Integer>> places = new HashSet<>();
		for (SkillNode node : SkillTree.ofPath(Octopus.PATH)) assertTrue(places.add(List.of(node.column(), node.row())), node.id());
		for (String own : List.of(Octopus.STRIKE.path(), Octopus.LIFT.path(), Octopus.WARD, Octopus.DIG)) assertEquals(1, HeroProgress.NEW.rank(own), own);
		assertEquals(0, HeroProgress.NEW.rank(Octopus.GRAB.path()));
		HeroProgress full = learn(Octopus.STEEL);
		assertEquals(0.45f, full.bonus(Octopus.PATH, Passive.DAMAGE), 1.0E-4);
		assertEquals(0.36f, full.bonus(Octopus.PATH, Passive.COST), 1.0E-4);
	}

	@Test
	void itGoesWithEverythingButTheHulkAndTheSpider() {
		List<String> all = List.of("iron_man", "soldier", "thor", "hulk", "mystic", "agent", "panther", "spider", "ant_man", Octopus.PATH);
		assertEquals(List.of("hulk", "spider"), PathConflicts.between(all, Octopus.PATH));
		assertTrue(PathConflicts.exclude("spider", Octopus.PATH) && PathConflicts.exclude(Octopus.PATH, "spider"));
	}

	@Test
	void jumpingTwiceLiftsAndTheKeyOfThatSkillFoldsThemAway() {
		SkillNode lift = SkillTree.get(Octopus.LIFT.path());
		assertEquals(Octopus.LIFT, lift.ability());
		assertEquals(Octopus.STOW, SkillTree.onKey(lift));
		assertEquals(lift, SkillTree.forAbility(Octopus.STOW));
	}
}
