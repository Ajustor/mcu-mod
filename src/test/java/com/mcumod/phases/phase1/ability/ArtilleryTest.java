package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.stark.ward.Legion;
import org.junit.jupiter.api.Test;

class ArtilleryTest {

	@Test
	void hotWeaponsHitHarder() {
		assertEquals(1f, Artillery.temper(0));
		assertEquals(1f, Artillery.temper(59.9f));
		assertEquals(1.2f, Artillery.temper(60));
		assertEquals(1.2f, Artillery.temper(100));
	}

	@Test
	void gunnersCoolSlowerWhileHotAndFasterWithTraining() {
		assertEquals(60f, Artillery.cooled(100, 100, false, 0), 0.01f);
		assertEquals(100 - 0.26f * 100, Artillery.cooled(100, 100, true, 0), 0.01f);
		assertEquals(50 - 0.4f * 10, Artillery.cooled(50, 10, true, 0), 0.01f, "nothing changes below");
		assertEquals(50 - 0.4f * 1.24f * 10, Artillery.cooled(50, 10, true, 3), 0.01f);
		assertEquals(0f, Artillery.cooled(1, 10, true, 0));
	}

	/** The same whether the game looks every tick or every ten. */
	@Test
	void coolingDoesNotDependOnHowOftenItIsCounted() {
		float each = 90, tens = 90;
		for (int i = 0; i < 200; i++) each = Artillery.cooled(each, 1, true, 2);
		for (int i = 0; i < 20; i++) tens = Artillery.cooled(tens, 10, true, 2);
		assertEquals(each, tens, 0.001f);
	}

	@Test
	void timeFromFullHeatToNone() {
		assertEquals(250, untilCold(false, 0), 1);
		assertEquals(304, untilCold(true, 0), 1);
		assertEquals(245, untilCold(true, 3), 1);
	}

	/** The jackhammer, two points, is added by the suits of the second phase. */
	@Test
	void theTrunkAndTheWayTakeEveryPoint() {
		if (SkillTree.ofPath(IronManAbilities.PATH).isEmpty()) Phase1Abilities.skillTrees();
		var iron = SkillTree.ofPath(IronManAbilities.PATH);
		int trunk = iron.stream().filter(n -> n.branch() == null).mapToInt(n -> n.cost() * n.maxRank()).sum();
		int way = iron.stream().filter(n -> Artillery.GUNNER.equals(n.branch())).mapToInt(n -> n.cost() * n.maxRank()).sum();
		assertEquals(16, trunk);
		assertEquals(17, way);
		assertEquals(35, HeroProgress.maxLevel(IronManAbilities.PATH));
		assertEquals(HeroProgress.maxLevel(IronManAbilities.PATH), trunk + 2 + way);
		int other = iron.stream().filter(n -> Legion.PROTOCOL.equals(n.branch())).mapToInt(n -> n.cost() * n.maxRank()).sum();
		assertEquals(way, other, "both ways take as many");
		oneWayClosesTheOther();
	}

	/** Not a test of its own: the tree is there for good once it has been made. */
	private static void oneWayClosesTheOther() {
		HeroProgress new35 = HeroProgress.NEW.addXp(IronManAbilities.PATH, 1_000_000);
		HeroProgress legion = new35.buy(SkillTree.get(Legion.PROTOCOL));
		assertEquals(Legion.PROTOCOL, legion.branch(IronManAbilities.PATH));
		assertEquals(0, legion.buy(SkillTree.get(Artillery.GUNNER)).rank(Artillery.GUNNER));
		HeroProgress gunner = new35.buy(SkillTree.get(Artillery.GUNNER));
		assertEquals(0, gunner.buy(SkillTree.get(Legion.PROTOCOL)).rank(Legion.PROTOCOL));
		for (int pass = 0; pass < 4; pass++) for (var node : SkillTree.ofPath(IronManAbilities.PATH)) if (!Artillery.GUNNER.equals(node.branch())) legion = legion.buy(node);
		for (String id : new String[]{Legion.PROTOCOL, Legion.REINFORCEMENTS.path(), Legion.TWINS, Legion.IRON_LEGION.path()}) assertEquals(1, legion.rank(id), id);
		assertEquals(3, legion.rank(Legion.PLATING));
		assertEquals(2, legion.points(IronManAbilities.PATH), "for the jackhammer");
	}

	private static int untilCold(boolean gunner, int training) {
		float heat = 100;
		int ticks = 0;
		for (; heat > 0; ticks++) heat = Artillery.cooled(heat, 1, gunner, training);
		return ticks;
	}
}
