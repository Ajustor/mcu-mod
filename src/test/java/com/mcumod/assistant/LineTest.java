package com.mcumod.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** An assistant without words for something would read its key out loud. */
class LineTest {

	private static JsonObject language(String which) throws IOException {
		try (InputStream in = LineTest.class.getResourceAsStream("/assets/mcu/lang/" + which + ".json")) {
			return new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonObject.class);
		}
	}

	private static int values(String words) {
		return words.replace("%%", "").split("%s", -1).length - 1;
	}

	@Test
	void everybodyHasWordsForEverything() throws IOException {
		JsonObject english = language("en_us"), french = language("fr_fr");
		for (Line line : Line.values()) {
			int values = -1;
			for (String who : new String[] {"jarvis", "friday", "edith", "karen"}) for (JsonObject language : new JsonObject[] {english, french}) {
				String key = "assistant.mcu." + who + "." + line.id();
				assertNotNull(language.get(key), key);
				int there = values(language.get(key).getAsString());
				if (values < 0) values = there;
				assertEquals(values, there, key);
			}
		}
	}
}
