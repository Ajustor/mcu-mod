package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.progression.SkillNode.Passive;
import com.mcumod.core.attachment.McuCodecs;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class HeroProgressTest {

	private static final String PATH = "test_path";
	private static final AbilityId PUNCH = AbilityId.parse("mcu:test_punch");
	private static final AbilityId KICK = AbilityId.parse("mcu:test_kick");
	private static final AbilityId RITE = AbilityId.parse("mcu:test_rite");
	private static final String BOOK = "test_book";
	private static SkillNode rite;
	private static SkillNode power;
	private static SkillNode kick;

	@BeforeAll
	static void tree() {
		SkillTree.register(SkillNode.ability(PUNCH, PATH, 0, 0, 0, 1));
		power = SkillNode.passive("test_power", PATH, 1, 0, 1, 3, Passive.DAMAGE, 0.1f, "test_punch");
		kick = SkillNode.ability(KICK, PATH, 2, 0, 1, 2, "test_power");
		SkillTree.register(power);
		SkillTree.register(kick);
		rite = SkillNode.ability(RITE, PATH, 3, 0, 2, 10, "test_kick").taught(BOOK);
		SkillTree.register(rite);
		SkillTree.register(SkillNode.passive("test_lore", PATH, 3, 1, 12, 3, Passive.HEAT, 0.1f).taught(BOOK));
		SkillTree.register(SkillNode.ability(AbilityId.parse("mcu:test_after"), PATH, 4, 0, 1, 1, "test_rite"));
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

	@Test
	void whatIsTaughtNeedsBothTheKnowledgeAndTheLevel() {
		assertFalse(rite.isInnate(), "or everyone would have it");
		assertEquals(0, atLevel(20).rank("test_rite"), "the level alone");
		assertEquals(0, atLevel(9).learn(BOOK).rank("test_rite"), "the book alone");
		HeroProgress p = atLevel(9).learn(BOOK);
		p = p.addXp(PATH, HeroProgress.xpForLevel(10) - HeroProgress.xpForLevel(9));
		assertEquals(1, p.rank("test_rite"), "comes by itself, whatever it hangs from");
		assertEquals(10, p.points(PATH), "and costs nothing");
		assertEquals(0, p.rank("test_lore"));
		assertEquals(0.2f, atLevel(13).learn(BOOK).bonus(PATH, Passive.HEAT), 1e-6f, "a rank a level");
		assertEquals(3, atLevel(20).learn(BOOK).rank("test_lore"));
	}

	@Test
	void whatIsTaughtCannotBeBought() {
		assertFalse(atLevel(20).canBuy(rite));
		assertFalse(atLevel(20).learn(BOOK).canBuy(rite));
		HeroProgress before = atLevel(20);
		assertSame(before, before.buy(rite));
		SkillNode after = SkillTree.get("test_after");
		assertFalse(before.canBuy(after));
		assertTrue(before.learn(BOOK).canBuy(after), "but opens the way like another");
	}

	@Test
	void aResetTakesNothingThatWasLearnt() {
		HeroProgress p = atLevel(12).learn(BOOK).buy(power).assign(ActionSlot.PRIMARY, RITE.toString()).respec(PATH);
		assertTrue(p.knows(BOOK));
		assertEquals(1, p.rank("test_rite"));
		assertEquals(0, p.rank("test_power"));
		assertEquals(12, p.points(PATH));
		assertEquals(RITE.toString(), p.assigned(ActionSlot.PRIMARY));
	}

	@Test
	void savesOfBeforeAreReadAndUnknownKnowledgeIsKept() {
		var old = McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"xp": {"test_path": 120}, "ranks": {"test_power": 2, "of_later": 1}, "loadout": ["mcu:test_punch"]}""")).getOrThrow();
		assertEquals(2, old.rank("test_power"));
		assertEquals(3, old.level(PATH));
		assertEquals(PUNCH.toString(), old.assigned(ActionSlot.PRIMARY));
		assertEquals(Set.of(), old.known());

		HeroProgress p = old.learn("of_a_later_version").learn(BOOK).addXp(PATH, 5).buy(power).assign(ActionSlot.PRIMARY, "").respec(PATH);
		var saved = McuCodecs.HERO_PROGRESS.encodeStart(JsonOps.INSTANCE, p).getOrThrow();
		HeroProgress back = McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, saved).getOrThrow();
		assertEquals(p, back);
		assertEquals(Set.of("of_a_later_version", BOOK), back.known());
		var wire = Unpooled.buffer();
		McuCodecs.HERO_PROGRESS_STREAM.encode(wire, p);
		assertEquals(p, McuCodecs.HERO_PROGRESS_STREAM.decode(wire), "its owner knows as much");
	}

	/** Nothing puts them on a key any more: an old save loses them, and the hammer keeps being called. */
	@Test
	void keysOfBeforeAreReadAsWhatIsLeftOfThem() {
		HeroProgress old = McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"ranks": {"hover_assist": 1}, "loadout": ["mcu:hover_assist", "mcu:mjolnir_throw", "mcu:shield_throw_basic", "mcu:test_punch"]}""")).getOrThrow();
		assertEquals("", old.assigned(ActionSlot.PRIMARY));
		assertEquals("mcu:mjolnir_call", old.assigned(ActionSlot.SECONDARY));
		assertEquals("", old.assigned(ActionSlot.UTILITY));
		assertEquals(PUNCH.toString(), old.assigned(ActionSlot.ULTIMATE));
		HeroProgress back = McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, McuCodecs.HERO_PROGRESS.encodeStart(JsonOps.INSTANCE, old).getOrThrow()).getOrThrow();
		assertEquals(old, back);
	}

	@Test
	void aGestureGoesOnNoKeyButWhatComesWithItMay() {
		String path = "test_gestures";
		AbilityId swing = AbilityId.parse("mcu:test_swing"), fetch = AbilityId.parse("mcu:test_fetch"), hurl = AbilityId.parse("mcu:test_hurl"), plain = AbilityId.parse("mcu:test_plain");
		for (AbilityId id : new AbilityId[]{swing, hurl, plain}) SkillTree.register(SkillNode.ability(id, path, 0, SkillTree.ofPath(path).size(), 1, 1));
		SkillTree.gesture(swing, fetch);
		SkillTree.gesture(hurl, null);
		assertEquals(fetch, SkillTree.onKey(SkillTree.get("test_swing")));
		assertEquals("test_swing", SkillTree.forAbility(fetch).id(), "learnt together");
		assertNull(SkillTree.onKey(SkillTree.get("test_hurl")));
		assertEquals("test_hurl", SkillTree.forAbility(hurl).id(), "still has to be learnt");
		assertEquals(plain, SkillTree.onKey(SkillTree.get("test_plain")));
	}

	@Test
	void takingABranchClosesTheOther() {
		String path = "test_branches";
		SkillNode left = SkillNode.passive("test_left", path, 0, 0, 1, 1, Passive.SPECIAL, 1f).in("test_left");
		SkillNode further = SkillNode.passive("test_further", path, 1, 0, 1, 1, Passive.SPECIAL, 1f, "test_left").in("test_left");
		SkillNode right = SkillNode.passive("test_right", path, 0, 1, 1, 1, Passive.SPECIAL, 1f).in("test_right");
		SkillNode trunk = SkillNode.passive("test_trunk", path, 0, 2, 1, 1, Passive.SPECIAL, 1f);
		for (SkillNode node : new SkillNode[]{left, further, right, trunk}) SkillTree.register(node);
		HeroProgress progress = HeroProgress.NEW.addXp(path, HeroProgress.xpForLevel(10)).buy(trunk);
		assertNull(progress.branch(path), "the trunk chooses nothing");
		assertTrue(progress.canBuy(left) && progress.canBuy(right));
		progress = progress.buy(left);
		assertEquals("test_left", progress.branch(path));
		assertTrue(progress.isClosed(right) && !progress.canBuy(right));
		assertSame(progress, progress.buy(right));
		assertTrue(progress.canBuy(further) && !progress.isClosed(trunk));
		progress = progress.respec(path);
		assertNull(progress.branch(path));
		assertTrue(progress.canBuy(right), "a reset opens both again");
	}

	@Test
	void eachPathHasItsOwnLastLevel() {
		String path = HeroPath.register(new HeroPath("test_long", 0, 35)).id();
		HeroProgress all = HeroProgress.NEW.addXp(path, Integer.MAX_VALUE).addXp(PATH, Integer.MAX_VALUE);
		assertEquals(35, all.level(path));
		assertEquals(HeroProgress.xpForLevel(35), all.xp(path));
		assertEquals(35, all.points(path));
		assertEquals(1f, all.levelProgress(path));
		assertEquals(30, all.level(PATH));
		assertEquals(HeroProgress.xpForLevel(30), all.xp(PATH));
		HeroProgress old = HeroProgress.NEW.addXp(path, HeroProgress.xpForLevel(30));
		assertEquals(30, old.level(path));
		assertEquals(31, old.addXp(path, HeroProgress.xpForLevel(31) - HeroProgress.xpForLevel(30)).level(path), "a save of level 30 goes on");
	}

	@Test
	void aBranchAndItsSummitTakeSeventeenPoints() {
		String path = "test_summit";
		SkillTree.branch(path, "test_way", 3, AbilityId.parse("mcu:test_first"), SkillNode.passive("test_training", path, 2, 3, 14, 3, Passive.SPECIAL, 1f, "test_first"), "test_last");
		SkillTree.summit(AbilityId.parse("mcu:test_crown"), "test_last");
		assertEquals(17, SkillTree.ofPath(path).stream().mapToInt(n -> n.cost() * n.maxRank()).sum());
		SkillNode crown = SkillTree.get("test_crown");
		assertEquals(4, crown.column());
		assertEquals(3, crown.row());
		assertEquals("test_way", crown.branch());
		assertEquals(30, crown.requiredLevel());
	}

	@Test
	void aSaveOfTheOldCapKeepsItsLevelAndGoesOn() {
		HeroProgress old = atLevel(20);
		assertEquals(20, old.level(PATH));
		assertEquals(21, old.addXp(PATH, HeroProgress.xpForLevel(21) - HeroProgress.xpForLevel(20)).level(PATH));
	}

	@Test
	void pointsCanBeWonOnceForEachThing() {
		HeroProgress hero = atLevel(5);
		int before = hero.points(PATH);
		HeroProgress won = hero.learn(HeroProgress.won(PATH, 2, "a/duel")).learn(HeroProgress.won(PATH, 2, "a/duel")).learn(HeroProgress.won(PATH, 1, "a/trail"));
		assertEquals(before + 3, won.points(PATH));
		assertEquals(0, won.won("another_path"));
		assertEquals(5, won.level(PATH), "a level is something else");
	}
}
