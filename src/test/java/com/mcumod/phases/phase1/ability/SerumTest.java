package com.mcumod.phases.phase1.ability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.attachment.McuCodecs;
import com.mcumod.core.progression.HeroPath;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import com.mcumod.core.progression.SkillNode;
import com.mcumod.core.progression.SkillTree;
import com.mcumod.phases.skull.SkullPath;
import com.mcumod.phases.winter.WinterPath;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** One path, two serums: Captain America and the Red Skull. */
class SerumTest {

	private static final String PATH = Serum.PATH;
	private static final List<String> BODY = List.of("soldier_charge", "soldier_endurance", "soldier_strength");
	private static HeroProgress captain, skull;

	@BeforeAll
	static void grow() {
		if (SkillTree.ofPath(PATH).isEmpty()) Phase1Abilities.skillTrees();
		if (SkillTree.get(SkullPath.COMMANDER) == null) SkullPath.skillTree();
		if (SkillTree.get(WinterPath.GHOST) == null) WinterPath.skillTree();
		captain = HeroProgress.NEW.addXp(PATH, 1_000_000);
		skull = captain.inject(Serum.FLAWED);
	}

	/** Everything that can be had with that way. */
	private static HeroProgress all(HeroProgress from, String way) {
		HeroProgress done = from.buy(SkillTree.get(way));
		for (int pass = 0; pass < 6; pass++) for (SkillNode node : SkillTree.ofPath(PATH)) done = done.buy(node);
		return done;
	}

	private static int points(Serum serum, String branch) {
		return SkillTree.ofPath(PATH).stream().filter(n -> n.isFor(serum) && Objects.equals(branch, n.branch())).mapToInt(n -> n.cost() * n.maxRank()).sum();
	}

	@Test
	void theBodyIsTheSameAndTheRestIsNot() {
		assertEquals(PATH, SoldierAbilities.PATH);
		assertEquals(BODY, SkillTree.ofPath(PATH).stream().filter(n -> n.serum() == null).map(SkillNode::id).toList());
		assertTrue(captain.tree(PATH).stream().noneMatch(n -> n.id().startsWith("skull_")));
		assertEquals(3 + 5 + 8, skull.tree(PATH).size());
		assertTrue(skull.tree(PATH).stream().allMatch(n -> BODY.contains(n.id()) || n.id().startsWith("skull_")));
	}

	@Test
	void theWinterSoldierIsOneMoreOfThem() {
		HeroProgress winter = captain.inject(Serum.WINTER);
		assertEquals(points(Serum.ERSKINE, null), points(Serum.WINTER, null));
		assertEquals(3 + 5 + 8, winter.tree(PATH).size());
		assertTrue(winter.tree(PATH).stream().allMatch(n -> BODY.contains(n.id()) || n.id().startsWith("winter_")));
		for (String way : new String[]{WinterPath.GHOST, WinterPath.FURY}) {
			assertEquals(points(Serum.ERSKINE, SoldierTactics.RAMPART), points(Serum.WINTER, way));
			HeroProgress done = all(winter, way);
			for (SkillNode node : SkillTree.ofPath(PATH)) assertEquals(node.isFor(Serum.WINTER) && (node.branch() == null || node.branch().equals(way)) ? node.maxRank() : 0, done.rank(node.id()), node.id());
		}
		assertEquals(1, winter.rank("winter_fist"));
		assertEquals(0, winter.rank("shield_throw_basic") + winter.rank("skull_volley") + skull.rank("winter_fist") + captain.rank("winter_fist"));
		assertEquals(Serum.WINTER, Serum.byId("winter"));
		assertEquals("winter_soldier", new HeroPath(PATH, 0).as(Serum.WINTER).id());
		assertEquals("agent", new HeroPath("agent", 0).as(Serum.WINTER).id());
	}

	@Test
	void bothTreesAskForAsMuch() {
		assertEquals(points(Serum.ERSKINE, null), points(Serum.FLAWED, null));
		for (String way : new String[]{SkullPath.COMMANDER, SkullPath.LIVING_WEAPON}) assertEquals(points(Serum.ERSKINE, SoldierTactics.RAMPART), points(Serum.FLAWED, way));
	}

	@Test
	void everythingOfOneWayCanBeHadAndNothingOfTheOthers() {
		for (String way : new String[]{SkullPath.COMMANDER, SkullPath.LIVING_WEAPON}) {
			HeroProgress done = all(skull, way);
			assertEquals(way, done.branch(PATH));
			for (SkillNode node : SkillTree.ofPath(PATH)) {
				boolean his = node.isFor(Serum.FLAWED) && (node.branch() == null || node.branch().equals(way));
				assertEquals(his ? node.maxRank() : 0, done.rank(node.id()), node.id());
			}
		}
	}

	@Test
	void whatIsOfTheOtherIsNotThere() {
		SkillNode slam = SkillTree.get("shield_slam"), marks = SkillTree.get("skull_marks");
		assertEquals(1, captain.rank("shield_throw_basic"));
		assertEquals(0, captain.rank("skull_volley"));
		assertEquals(0, skull.rank("shield_throw_basic"));
		assertEquals(1, skull.rank("skull_volley"));
		assertFalse(captain.canBuy(marks) || skull.canBuy(slam) || skull.canBuy(SkillTree.get(SoldierTactics.RAMPART)));
		assertSame(skull, skull.buy(slam));
		// Bought by whatever means: it is worth nothing, costs nothing and takes no way.
		HeroProgress odd = new HeroProgress(skull.xp(), Map.of("shield_slam", 1, SoldierTactics.RAMPART, 1, "soldier_charge", 1), List.of(), Set.of(), Serum.FLAWED);
		assertEquals(0, odd.rank("shield_slam"));
		assertEquals(29, odd.points(PATH));
		assertNull(odd.branch(PATH));
		assertTrue(odd.canBuy(SkillTree.get(SkullPath.COMMANDER)));
	}

	@Test
	void theOtherSerumGivesThePointsBackAndKeepsTheLevel() {
		HeroProgress before = all(captain, SoldierTactics.SHIELD_MASTER).learn("a_book").assign(ActionSlot.SLOT_6, SoldierAbilities.SLAM.toString()).assign(ActionSlot.SLOT_8, "mcu:grapple").addXp("agent", 500);
		HeroProgress after = before.inject(Serum.FLAWED);
		assertEquals(Serum.FLAWED, after.serum());
		assertEquals(before.xp(), after.xp());
		assertEquals(HeroProgress.MAX_LEVEL, after.points(PATH));
		assertNull(after.branch(PATH));
		for (String id : BODY) assertEquals(0, after.rank(id), id);
		assertEquals("", after.assigned(ActionSlot.SLOT_6));
		assertEquals("mcu:grapple", after.assigned(ActionSlot.SLOT_8), "what is of another path stays");
		assertTrue(after.knows("a_book"));

		HeroProgress back = all(after, SkullPath.COMMANDER).assign(ActionSlot.PRIMARY, SkullPath.VOLLEY.toString()).inject(Serum.ERSKINE);
		assertEquals(Serum.ERSKINE, back.serum());
		assertEquals(HeroProgress.MAX_LEVEL, back.points(PATH));
		assertEquals("", back.assigned(ActionSlot.PRIMARY), "though nobody had to learn it");
		assertTrue(back.canBuy(SkillTree.get(SoldierTactics.RAMPART)));
		assertSame(back, back.inject(Serum.ERSKINE));
	}

	@Test
	void nothingElseChangesTheSerum() {
		HeroProgress p = skull.buy(SkillTree.get("soldier_charge")).learn("a_book").addXp(PATH, 5).assign(ActionSlot.SLOT_5, SkullPath.VOLLEY.toString()).respec("agent").respec(PATH);
		assertEquals(Serum.FLAWED, p.serum());
	}

	@Test
	void aSaveOfBeforeIsOfErskineAndTheFlawedOneIsKept() {
		HeroProgress old = McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, JsonParser.parseString("""
				{"xp": {"soldier": 7600}, "ranks": {"soldier_charge": 1, "shield_ricochet": 2, "rampart": 1}, "loadout": ["mcu:shield_slam"]}""")).getOrThrow();
		assertEquals(Serum.ERSKINE, old.serum());
		assertEquals(20, old.level(PATH));
		assertEquals(SoldierTactics.RAMPART, old.branch(PATH));
		assertEquals("mcu:shield_slam", old.assigned(ActionSlot.PRIMARY));

		HeroProgress p = all(skull, SkullPath.LIVING_WEAPON);
		assertEquals(p, McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, McuCodecs.HERO_PROGRESS.encodeStart(JsonOps.INSTANCE, p).getOrThrow()).getOrThrow());
		var wire = Unpooled.buffer();
		McuCodecs.HERO_PROGRESS_STREAM.encode(wire, p);
		assertEquals(p, McuCodecs.HERO_PROGRESS_STREAM.decode(wire), "its owner knows as much");
		assertEquals(Serum.ERSKINE, McuCodecs.HERO_PROGRESS.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"serum\": \"of_a_later_version\"}")).getOrThrow().serum());
	}

	@Test
	void theyHaveNamesOfTheirOwn() {
		HeroPath path = HeroPath.byId(PATH);
		assertSame(path, path.as(Serum.ERSKINE));
		assertEquals("red_skull", path.as(Serum.FLAWED).id());
		assertNull(HeroPath.byId("red_skull"), "it is no path of its own");
	}
}
