package com.mcumod.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Whoever leaves takes along what was theirs: their guards, their webs, what they were about to do. */
class LeavingTest {

	/**
	 * The end of a connection is told by the thread of the network when it is cut from outside: whoever changes the world then
	 * does it under the feet of the server, which may be going through its entities at that time, and dies of it.
	 */
	@Test
	void nobodyListensToTheEndOfTheConnection() throws IOException {
		List<String> deaf = new ArrayList<>();
		int told = 0;
		List<Path> classes;
		try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/mcumod"))) {
			classes = files.filter(f -> f.toString().endsWith(".java")).toList();
		}
		for (Path file : classes) {
			String source = Files.readString(file);
			if (source.matches("(?s).*Server(Play|Configuration|Login)ConnectionEvents\\s*\\.\\s*DISCONNECT\\b.*") || source.matches("(?s).*import static [^;]*ConnectionEvents\\.(DISCONNECT|\\*);.*")) deaf.add(file.getFileName().toString());
			if (source.contains("ServerPlayerEvents.LEAVE.register(")) told++;
		}
		assertEquals(List.of(), deaf, "ServerPlayerEvents.LEAVE is the way to be told: on the thread of the server, once, before they are saved");
		assertTrue(told >= 10, "it looks at them (" + told + ")");
	}
}
