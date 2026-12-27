package com.mcumod.phases.ultron;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mcumod.phases.story.Act;
import com.mcumod.phases.story.Goal;
import com.mcumod.phases.story.Story;
import com.mcumod.phases.story.StoryProgress;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The file of the third act, after those of the first two. */
class UltronActTest {

	private static Act act(String name) throws java.io.IOException {
		return Act.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/mcu/mcu/act/" + name + ".json")))).getOrThrow();
	}

	private static Story story() throws java.io.IOException {
		return new Story(Map.of("mcu:ultron", act("ultron"), "mcu:loki", act("loki"), "mcu:hydra", act("hydra")));
	}

	/** One mission at a time from the first act to the last, each goal leading somewhere. */
	@Test
	void theThirdActFollowsTheSecond() throws java.io.IOException {
		Story story = story();
		StoryProgress progress = StoryProgress.NEW;
		for (Story.Entry expected : story.entries()) {
			assertEquals(List.of(expected), story.open(progress));
			for (int i = 0; i < expected.mission().goals().size(); i++) {
				Goal goal = expected.mission().goals().get(i);
				assertTrue(!expected.place(i).isEmpty(), expected.id() + " " + i);
				progress = goal.kind() == Goal.Kind.TALK ? story.talk(progress, goal.target()) : progress.atLeast(goal.deed(), goal.count());
			}
			assertTrue(story.finished(progress).contains(expected), expected.id());
			progress = progress.finish(expected.id());
		}
		assertTrue(story.open(progress).isEmpty());
	}

	/** The names the code counts under are those the file asks for. */
	@Test
	void theTownAsksForWhatTheEventGives() throws java.io.IOException {
		Story.Entry town = story().get(Uprisings.ACT + "/sokovia");
		assertTrue(town.mission().goals().stream().anyMatch(g -> g.deed().equals("use:" + Uprisings.HELD)));
		for (int i = 0; i < 4; i++) assertEquals("mcu:sokovia", town.place(i));
	}

	@Test
	void aSuitMendsAndStopsWhenItIsWhole() {
		assertEquals(95, SelfRepair.mended(100, 500));
		assertEquals(4, SelfRepair.mended(5, 40));
		assertEquals(0, SelfRepair.mended(2, 500));
	}
}
