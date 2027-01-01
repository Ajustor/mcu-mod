package com.mcumod.phases.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mcumod.phases.side.Side;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Which missions are told to whom, what becomes of them when one changes sides, and what is handed over. */
class SideStoryTest {

	private static final Path ACTS = Path.of("src/main/resources/data/mcu/mcu/act");
	private static final Story STORY = everything();

	private static Story everything() {
		Map<String, Act> acts = new HashMap<>();
		for (String name : List.of("hydra", "loki", "ultron", "darkness", "infinity", "hydra_orders", "wings", "wings_orders", "ghost", "ghost_orders", "aim")) {
			try {
				acts.put("mcu:" + name, Act.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(ACTS.resolve(name + ".json")))).getOrThrow());
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return new Story(acts);
	}

	private static List<String> open(StoryProgress progress) {
		return STORY.open(progress).stream().map(Story.Entry::id).toList();
	}

	@Test
	void anActWithoutASideIsForEverybodyButHydra() {
		for (Side side : Side.values()) assertEquals(side != Side.HYDRA, Act.isFor(Side.FREE, side));
		for (Side act : List.of(Side.SHIELD, Side.HYDRA)) for (Side side : Side.values()) assertEquals(act == side, Act.isFor(act, side));
		assertEquals(Side.FREE, new Act(1, List.of()).side());
		for (Story.Entry entry : STORY.entries()) assertEquals(entry.act().endsWith("_orders") ? Side.HYDRA : Side.FREE, entry.side(), entry.id());
	}

	@Test
	void eachSideSeesItsOwn() {
		assertEquals(List.of("mcu:hydra/contact"), open(StoryProgress.NEW));
		assertEquals(List.of("mcu:hydra/contact"), open(StoryProgress.NEW.as(Side.SHIELD)));
		assertEquals(List.of("mcu:hydra_orders/insignia"), open(StoryProgress.NEW.as(Side.HYDRA)));
	}

	@Test
	void whatWasDoneIsKeptWhileOneIsElsewhere() {
		StoryProgress before = StoryProgress.NEW.finish("mcu:hydra/contact").atLeast("reach:mcu:hydra_outpost", 1).add("defeat:#mcu:hydra", 2);
		StoryProgress there = before.as(Side.HYDRA);
		assertEquals(List.of("mcu:hydra_orders/insignia"), open(there));
		assertTrue(STORY.finished(there).isEmpty());
		// What happens there does not change what waits here.
		StoryProgress back = STORY.talk(there, "strucker").finish("mcu:hydra_orders/insignia").as(Side.FREE);
		assertEquals(List.of("mcu:hydra/signal"), open(back));
		assertEquals(1, STORY.current(back, STORY.get("mcu:hydra/signal")));
		assertEquals(2, STORY.count(back, STORY.get("mcu:hydra/signal"), 1));
		assertTrue(back.isDone("mcu:hydra_orders/insignia"));
		assertEquals(List.of("mcu:hydra_orders/heads"), open(back.as(Side.HYDRA)));
	}

	@Test
	void theSideFollowsEveryChangeAndIsNeverSaved() {
		StoryProgress there = StoryProgress.NEW.as(Side.HYDRA);
		assertEquals(Side.HYDRA, there.add("a", 1).atLeast("b", 1).finish("c").found("d", new StoryProgress.Place(Goal.OVERWORLD, 1, 2)).quiet(true).side());
		assertSame(there, there.as(Side.HYDRA));
		var json = StoryProgress.CODEC.encodeStart(JsonOps.INSTANCE, there.add("a", 1)).getOrThrow();
		assertFalse(json.toString().contains("side"), json.toString());
		assertEquals(Side.FREE, StoryProgress.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().side());
	}

	@Test
	void savesFromBeforeOpenWhatTheyDid() {
		StoryProgress old = StoryProgress.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"deeds\":{\"use:mcu:pegasus\":1},\"done\":[\"mcu:hydra/contact\"]}")).getOrThrow();
		assertEquals(List.of("mcu:hydra/signal"), open(old));
	}

	@Test
	void anUnknownSideIsRefused() {
		assertTrue(Act.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"order\":1,\"side\":\"nobody\",\"missions\":[]}")).error().isPresent());
		Act act = STORY.get("mcu:hydra_orders/insignia") == null ? null : new Act(0, List.of(), Side.HYDRA);
		assertNotNull(act);
		assertEquals(act, Act.CODEC.parse(JsonOps.INSTANCE, Act.CODEC.encodeStart(JsonOps.INSTANCE, act).getOrThrow()).getOrThrow());
	}

	@Test
	void whatIsHandedOverIsAskedForFirst() {
		StoryProgress there = StoryProgress.NEW.as(Side.HYDRA);
		assertTrue(STORY.awaited(there, "strucker").isEmpty());
		Story.Entry insignia = STORY.get("mcu:hydra_orders/insignia");
		assertEquals(there, STORY.deliver(there, insignia)); // not before he asked
		StoryProgress asked = STORY.talk(there, "strucker");
		assertEquals(List.of(insignia), STORY.awaited(asked, "strucker"));
		assertTrue(STORY.awaited(asked, "zemo").isEmpty());
		// Having carried some, or used some elsewhere, is not giving them.
		assertEquals(1, STORY.current(asked.atLeast("deliver:mcu:tesseract_cell", 4).atLeast("obtain:mcu:tesseract_cell", 4), insignia));
		StoryProgress given = STORY.deliver(asked, insignia);
		assertEquals(4, STORY.count(given, insignia, 1));
		assertEquals(List.of(insignia), STORY.finished(given));
	}

	/** From the first to the last, by somebody who did everything for Fury before: none of it is done in advance but what may be, and nothing stands in the way. */
	@Test
	void theWingsThenTheGhostOnBothSides() {
		for (Side side : List.of(Side.FREE, Side.HYDRA)) {
			String orders = side == Side.HYDRA ? "_orders" : "", who = side == Side.HYDRA ? "zemo" : "captain_rogers";
			StoryProgress progress = StoryProgress.NEW.as(side);
			for (Story.Entry entry : STORY.entries()) if (entry.act().startsWith("mcu:hydra")) progress = progress.finish(entry.id());
			for (String id : List.of("wings" + orders + "/plans", "wings" + orders + "/flight", "ghost" + orders + "/shadow", "ghost" + orders + "/friend")) {
				Story.Entry entry = STORY.get("mcu:" + id);
				assertTrue(open(progress).contains("mcu:" + id), id);
				assertEquals(who, entry.mission().giver(), id);
				for (int i = 0; i < entry.mission().goals().size(); i++) {
					Goal goal = entry.mission().goals().get(i);
					assertEquals(i, STORY.current(progress, entry), id);
					progress = goal.kind() == Goal.Kind.TALK ? STORY.talk(progress, who) : progress.atLeast(goal.deed(), goal.count());
				}
				assertTrue(STORY.finished(progress).contains(entry), id);
				progress = progress.finish(entry.id());
			}
			assertTrue(entriesOf(progress, "ghost").isEmpty() && entriesOf(progress, "wings").isEmpty());
		}
	}

	@Test
	void theArcherWaitsForThoseFurySent() {
		StoryProgress progress = StoryProgress.NEW.finish("mcu:hydra/contact");
		assertTrue(entriesOf(progress, "aim").isEmpty());
		progress = progress.finish("mcu:hydra/signal");
		assertEquals(List.of("mcu:aim/contest"), entriesOf(progress, "aim"));
		assertTrue(entriesOf(progress.as(Side.HYDRA), "aim").isEmpty());
		for (String id : List.of("mcu:aim/contest", "mcu:aim/partner")) {
			Story.Entry entry = STORY.get(id);
			assertEquals("clint_barton", entry.mission().giver());
			for (Goal goal : entry.mission().goals()) progress = goal.kind() == Goal.Kind.TALK ? STORY.talk(progress, "clint_barton") : progress.atLeast(goal.deed(), goal.count());
			assertTrue(STORY.finished(progress).contains(entry), id);
			progress = progress.finish(id);
		}
		assertTrue(entriesOf(progress, "aim").isEmpty());
	}

	private static List<String> entriesOf(StoryProgress progress, String act) {
		return open(progress).stream().filter(id -> id.startsWith("mcu:" + act)).toList();
	}

	@Test
	void hydraOrdersHoldTogether() {
		StoryProgress progress = StoryProgress.NEW.add("use:mcu:pegasus", 1).atLeast("defeat:mcu:red_skull", 1).as(Side.HYDRA);
		int experience = 0;
		for (String id : List.of("insignia", "heads", "pegasus", "skull")) {
			Story.Entry entry = STORY.get("mcu:hydra_orders/" + id);
			assertEquals(List.of(entry), STORY.open(progress));
			for (int i = 0; i < entry.mission().goals().size(); i++) {
				Goal goal = entry.mission().goals().get(i);
				assertEquals(i, STORY.current(progress, entry), id);
				assertFalse(entry.place(i).isEmpty(), id);
				progress = switch (goal.kind()) {
					case TALK -> STORY.talk(progress, goal.target());
					case DELIVER -> STORY.deliver(progress, entry);
					default -> progress.atLeast(goal.deed(), goal.count());
				};
			}
			assertTrue(STORY.finished(progress).contains(entry), id);
			assertTrue(entry.mission().rewards().stream().noneMatch(reward -> reward.item().contains("stone") || reward.item().equals("mcu:tesseract")), id);
			progress = progress.finish(entry.id());
			experience += entry.mission().experience();
		}
		assertEquals(List.of("mcu:wings_orders/plans"), open(progress));
		assertEquals(160 + 240 + 280 + 360, experience);
	}

	private static final List<String> RIVALS = List.of("rival_crossbones", "rival_whiplash", "rival_mordo", "rival_abomination", "rival_killmonger");

	private static Story rivals() {
		Map<String, Act> acts = new HashMap<>();
		for (String name : RIVALS) {
			try {
				acts.put("mcu:" + name, Act.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(ACTS.resolve(name + ".json")))).getOrThrow());
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		return new Story(acts);
	}

	@Test
	void aRivalIsOnlyForHisHeroWhateverTheirSide() {
		Story story = rivals();
		assertTrue(story.open(StoryProgress.NEW).isEmpty());
		for (Side side : Side.values()) assertEquals(List.of("mcu:rival_whiplash/trail"), story.open(StoryProgress.NEW.with(java.util.Set.of("iron_man")).as(side)).stream().map(Story.Entry::id).toList());
	}

	@Test
	void oneRivalAtATimeAndWhatWasBegunFirst() {
		Story story = rivals();
		StoryProgress two = StoryProgress.NEW.with(java.util.Set.of("panther", "soldier"));
		assertEquals(List.of("mcu:rival_crossbones/trail"), story.open(two).stream().map(Story.Entry::id).toList());
		StoryProgress begun = two.finish("mcu:rival_killmonger/trail");
		assertEquals(List.of("mcu:rival_killmonger/trial"), story.open(begun).stream().map(Story.Entry::id).toList());
		StoryProgress over = begun.finish("mcu:rival_killmonger/trial").finish("mcu:rival_killmonger/duel");
		assertEquals(List.of("mcu:rival_crossbones/trail"), story.open(over).stream().map(Story.Entry::id).toList());
	}

	@Test
	void everyRivalHasThreeMissionsWorthFourPoints() {
		for (String name : RIVALS) {
			List<Story.Entry> his = rivals().entries().stream().filter(entry -> entry.act().equals("mcu:" + name)).toList();
			assertEquals(List.of("trail", "trial", "duel"), his.stream().map(entry -> entry.mission().id()).toList());
			assertEquals(4, his.stream().mapToInt(entry -> entry.mission().points()).sum());
			String who = name.substring("rival_".length());
			assertTrue(his.getLast().mission().rewards().stream().anyMatch(reward -> reward.item().equals("mcu:trophy_" + who + "_helmet")), who);
		}
	}
}
