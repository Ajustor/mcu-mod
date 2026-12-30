package com.mcumod.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Alone, one opens a world after another in the same game: what a class keeps about somebody or some place has to go with the world. */
class OldWorldTest {

	private static final Pattern KEPT = Pattern.compile("static final (\\w+<[^=;]*>) (\\w+) = (?!new WeakHashMap|new java\\.util\\.WeakHashMap|Collections\\.newSetFromMap\\(new WeakHashMap|List\\.of|Map\\.of|Set\\.of)");
	private static final Pattern ALIVE = Pattern.compile("\\b(UUID|ServerPlayer|Player|Entity|LivingEntity|ItemEntity|SuitSentry|ServerLevel|Level|BlockPos|GlobalPos|MinecraftServer)\\b");
	/** Emptied in another way than all at once by their own class, and how. */
	private static final Map<String, String> OTHERWISE = Map.of(
			"JarvisBases.ALL", "each world when it is unloaded",
			"CableNetworks.ALL", "each world when it is unloaded",
			"Snap.DOOMED", "each server when it stops");

	@Test
	void nothingOutlivesItsWorld() throws IOException {
		Map<String, String> left = new TreeMap<>();
		int seen = 0;
		List<Path> classes;
		try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/mcumod"))) {
			classes = files.filter(f -> f.toString().endsWith(".java")).toList();
		}
		for (Path file : classes) {
			String source = Files.readString(file);
			for (Matcher kept = KEPT.matcher(source); kept.find();) {
				String type = kept.group(1), field = kept.group(2);
				// What is asked about somebody is not somebody.
				if (type.matches(".*(Predicate|Function|Consumer|Supplier|EntityType|EntityDataAccessor|DataComponentType|AttachmentType|ResourceKey|TagKey)<.*") || !ALIVE.matcher(type).find()) continue;
				seen++;
				String name = file.getFileName().toString().replace(".java", "") + "." + field;
				if (!OTHERWISE.containsKey(name) && !source.contains(field + ".clear()")) left.put(name, type);
			}
		}
		assertTrue(seen > 40, "it looks at them (" + seen + ")");
		assertEquals(Map.of(), left, "never emptied: ServerLifecycleEvents.SERVER_STOPPED is the time for it");
	}
}
