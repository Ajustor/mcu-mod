package com.mcumod.phases.dormammu;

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

/** The file of the fourth act, after those of the first three. The deeds of Asgard are made up here. */
class DarknessActTest {

	private static Act act(String name) throws java.io.IOException {
		return Act.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(Path.of("src/main/resources/data/mcu/mcu/act/" + name + ".json")))).getOrThrow();
	}

	private static Story story() throws java.io.IOException {
		return new Story(Map.of("mcu:darkness", act("darkness"), "mcu:ultron", act("ultron"), "mcu:loki", act("loki"), "mcu:hydra", act("hydra")));
	}

	/** One mission at a time from the first act to the last, each goal leading somewhere. */
	@Test
	void theFourthActFollowsTheThird() throws java.io.IOException {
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

	/** The names the code counts under are those the file asks for, and those agreed on with the other half. */
	@Test
	void theFileAsksForWhatTheCodeGives() throws java.io.IOException {
		Story story = story();
		for (String deed : List.of("use:" + Breaches.CLOSED, "use:" + TimeLoop.BARGAIN, "use:mcu:heimdall", "use:mcu:ragnarok")) assertTrue(story.asksFor(deed), deed);
	}
}
