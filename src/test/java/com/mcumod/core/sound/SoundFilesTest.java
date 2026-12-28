package com.mcumod.core.sound;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** What the code names, sounds.json lists, the folder holds and the languages say. */
class SoundFilesTest {

	private static final Path ASSETS = Path.of("src/main/resources/assets/mcu"), LANG = Path.of("src/main/generated/assets/mcu/lang");

	private static JsonObject json(Path file) throws Exception {
		return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
	}

	@Test
	void everySoundIsThere() throws Exception {
		var named = new TreeSet<String>();
		var names = Pattern.compile("= add\\(\"(\\w+)\"\\)").matcher(Files.readString(Path.of("src/main/java/com/mcumod/core/McuSounds.java")));
		while (names.find()) named.add(names.group(1));
		JsonObject listed = json(ASSETS.resolve("sounds.json"));
		assertEquals(named, new TreeSet<>(listed.keySet()));

		var used = new TreeSet<String>();
		for (String name : named) {
			JsonObject sound = listed.getAsJsonObject(name);
			sound.getAsJsonArray("sounds").forEach(file -> used.add(file.getAsString().substring("mcu:".length()) + ".ogg"));
			for (String language : new String[] {"en_us", "fr_fr"}) {
				assertTrue(json(LANG.resolve(language + ".json")).has(sound.get("subtitle").getAsString()), name + " has no subtitle in " + language);
			}
		}
		try (var files = Files.list(ASSETS.resolve("sounds"))) {
			assertEquals(used, new TreeSet<>(files.map(f -> f.getFileName().toString()).toList()));
		}
	}
}
