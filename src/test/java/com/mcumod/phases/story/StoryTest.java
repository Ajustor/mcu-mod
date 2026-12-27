package com.mcumod.phases.story;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StoryTest {

	private static Mission mission(String id, List<String> needs, Goal... goals) {
		return new Mission(id, "fury", List.of(goals), needs, List.of(), 0);
	}

	private static final Goal REACH = Goal.of(Goal.Kind.REACH, "mcu:base", 1), KILL = Goal.of(Goal.Kind.DEFEAT, "#mcu:hydra", 3), TALK = Goal.of(Goal.Kind.TALK, "fury", 1);
	private static final Story STORY = new Story(Map.of(
			"mcu:two", new Act(2, List.of(mission("c", List.of("mcu:one/b"), REACH, TALK))),
			"mcu:one", new Act(1, List.of(mission("a", List.of(), REACH, KILL, TALK), mission("b", List.of("a"), KILL)))));

	private static StoryProgress finishAll(StoryProgress progress) {
		for (Story.Entry entry : STORY.finished(progress)) progress = progress.finish(entry.id());
		return progress;
	}

	@Test
	void actsAreToldInOrderAndOneMissionOpensTheNext() {
		assertEquals(List.of("mcu:one/a", "mcu:one/b", "mcu:two/c"), STORY.entries().stream().map(Story.Entry::id).toList());
		assertEquals(List.of("mcu:one/a"), STORY.open(StoryProgress.NEW).stream().map(Story.Entry::id).toList());
		StoryProgress further = StoryProgress.NEW.finish("mcu:one/a").finish("mcu:one/b");
		assertEquals(List.of("mcu:two/c"), STORY.open(further).stream().map(Story.Entry::id).toList());
	}

	@Test
	void whatWasDoneBeforeCounts() {
		StoryProgress before = StoryProgress.NEW.add(KILL.deed(), 5);
		Story.Entry a = STORY.get("mcu:one/a");
		assertEquals(3, STORY.count(before, a, 1));
		assertEquals(0, STORY.current(before, a));
		StoryProgress there = before.atLeast(REACH.deed(), 1);
		assertEquals(2, STORY.current(there, a));
		// A word is all it takes, and b, already done, goes with it.
		StoryProgress said = STORY.talk(there, "fury");
		assertEquals(List.of("mcu:one/a", "mcu:one/b"), STORY.finished(said).stream().map(Story.Entry::id).toList());
	}

	@Test
	void talkingTooEarlyChangesNothing() {
		assertEquals(StoryProgress.NEW, STORY.talk(StoryProgress.NEW, "fury"));
		StoryProgress ready = StoryProgress.NEW.atLeast(REACH.deed(), 1).add(KILL.deed(), 3);
		assertEquals(ready, STORY.talk(ready, "somebody else"));
		// The word that ended one mission does not end the next.
		StoryProgress after = finishAll(STORY.talk(ready, "fury"));
		assertEquals(List.of("mcu:two/c"), STORY.open(after).stream().map(Story.Entry::id).toList());
		assertTrue(STORY.finished(after).isEmpty());
	}

	@Test
	void placesFollowTheGoalBefore() {
		Story.Entry a = STORY.get("mcu:one/a");
		assertEquals("mcu:base", a.place(0));
		assertEquals("mcu:base", a.place(1));
		assertEquals("", STORY.get("mcu:one/b").place(0));
		assertEquals(-12, Goal.fixed("-12,40")[0]);
		assertEquals(null, Goal.fixed("mcu:base"));
	}

	@Test
	void savedAndReadBack() {
		StoryProgress progress = StoryProgress.NEW.add(KILL.deed(), 2).finish("mcu:one/a").found("mcu:base", new StoryProgress.Place(Goal.OVERWORLD, 5, -7)).quiet(true);
		var json = StoryProgress.CODEC.encodeStart(JsonOps.INSTANCE, progress).getOrThrow();
		assertEquals(progress, StoryProgress.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
		assertEquals(StoryProgress.NEW, StoryProgress.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
	}

	/** The file of the first act: it can be read, every need exists, and it can be played to its end. */
	@Test
	void theFirstActHoldsTogether() throws Exception {
		Act act = Act.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/mcu/mcu/act/hydra.json")))).getOrThrow();
		Story story = new Story(Map.of("mcu:hydra", act));
		for (Story.Entry entry : story.entries()) for (String need : entry.mission().needs()) assertNotNull(story.get(entry.act() + "/" + need));
		StoryProgress progress = StoryProgress.NEW;
		for (int mission = 0; mission < act.missions().size(); mission++) {
			List<Story.Entry> open = story.open(progress);
			assertEquals(1, open.size());
			Story.Entry entry = open.getFirst();
			assertFalse(entry.place(0).isEmpty());
			for (Goal goal : entry.mission().goals()) {
				progress = goal.kind() == Goal.Kind.TALK ? story.talk(progress, goal.target()) : progress.atLeast(goal.deed(), goal.count());
			}
			assertTrue(story.finished(progress).contains(entry));
			progress = progress.finish(entry.id());
		}
		assertTrue(story.open(progress).isEmpty());
	}
}
