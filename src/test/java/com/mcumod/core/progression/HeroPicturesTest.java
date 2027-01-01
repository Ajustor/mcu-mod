package com.mcumod.core.progression;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A picture that is missing is a black and purple square, and nothing says so. */
class HeroPicturesTest {

	private static final Path GUI = Path.of("src/main/resources/assets/mcu/textures/gui");

	@Test
	void everyPathHasItsPlanBehindTheScreens() throws IOException {
		List<String> paths;
		try (Reader in = Files.newBufferedReader(Path.of("src/main/generated/assets/mcu/lang/en_us.json"))) {
			paths = JsonParser.parseReader(in).getAsJsonObject().keySet().stream().filter(key -> key.startsWith("start.mcu.") && key.endsWith(".desc")).map(key -> key.split("\\.")[2]).toList();
		}
		assertTrue(paths.contains("chaos") && paths.size() > 10, paths::toString);
		for (String path : paths) assertTrue(Files.exists(GUI.resolve("blueprint/" + path + ".png")), path);
	}
}
