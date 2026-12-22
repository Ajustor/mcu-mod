package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.progression.SkillNode.Passive;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HeroProgressTest {

	private static final String PATH = "test_path";
	private static final AbilityId PUNCH = AbilityId.parse("mcu:test_punch");
	private static final AbilityId KICK = AbilityId.parse("mcu:test_kick");
	private static SkillNode power;
	private static SkillNode kick;

	@BeforeAll
	static void tree() {
		SkillTree.register(SkillNode.ability(PUNCH, PATH, 0, 0, 0, 1));
		power = SkillNode.passive("test_power", PATH, 1, 0, 1, 3, Passive.DAMAGE, 0.1f, "test_punch");
		kick = SkillNode.ability(KICK, PATH, 2, 0, 1, 2, "test_power");
		SkillTree.register(power);
		SkillTree.register(kick);
	}

	private static HeroProgress atLevel(int level) {
		return HeroProgress.NEW.addXp(PATH, HeroProgress.xpForLevel(level));
	}

	@Test
	void levelsFollowTheCurveAndStopAtTheCap() {
		assertEquals(1, HeroProgress.NEW.level(PATH));
		assertEquals(1, HeroProgress.NEW.addXp(PATH, HeroProgress.xpForLevel(2) - 1).level(PATH));
		assertEquals(2, atLevel(2).level(PATH));
		assertEquals(HeroProgress.MAX_LEVEL, atLevel(5).addXp(PATH, Integer.MAX_VALUE).level(PATH));
	}

	@Test
	void innateNodesAreKnownWithoutPoints() {
		assertEquals(1, HeroProgress.NEW.rank("test_punch"));
		assertEquals(1, HeroProgress.NEW.points(PATH));
	}

	@Test
	void buyingNeedsPointsLevelAndParents() {
		assertFalse(atLevel(5).canBuy(kick), "parent not learned");
		HeroProgress one = HeroProgress.NEW.buy(power);
		assertEquals(1, one.rank("test_power"));
		assertEquals(0, one.points(PATH));
		assertSame(one, one.buy(power), "no point left");
		assertTrue(atLevel(2).buy(power).canBuy(kick));
	}

	@Test
	void eachRankAsksForOneMoreLevel() {
		HeroProgress three = atLevel(3).buy(power).buy(power).buy(power);
		assertEquals(3, three.rank("test_power"));
		assertEquals(0.3f, three.bonus(PATH, Passive.DAMAGE), 1e-6f);
		assertEquals(2, atLevel(2).buy(power).buy(power).buy(power).rank("test_power"));
	}

	@Test
	void anAbilitySitsOnOneKeyOnly() {
		HeroProgress p = HeroProgress.NEW.assign(ActionSlot.PRIMARY, PUNCH.toString()).assign(ActionSlot.SLOT_8, PUNCH.toString());
		assertEquals("", p.assigned(ActionSlot.PRIMARY));
		assertEquals(PUNCH.toString(), p.assigned(ActionSlot.SLOT_8));
		assertEquals("", p.assign(ActionSlot.SLOT_8, "").assigned(ActionSlot.SLOT_8));
	}

	@Test
	void respecRefundsAndFreesLockedKeysOnly() {
		HeroProgress p = atLevel(3).buy(power).buy(kick)
				.assign(ActionSlot.PRIMARY, PUNCH.toString()).assign(ActionSlot.UTILITY, KICK.toString()).respec(PATH);
		assertEquals(3, p.points(PATH));
		assertEquals(PUNCH.toString(), p.assigned(ActionSlot.PRIMARY));
		assertEquals("", p.assigned(ActionSlot.UTILITY));
	}
}
