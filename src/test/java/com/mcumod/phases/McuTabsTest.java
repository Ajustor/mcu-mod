package com.mcumod.phases;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Every item has its place in the creative tabs. The scene "creativetabs" asks the same of the game itself. */
class McuTabsTest {

	/** An item has a file there or the generated data refuse to be written; the Arc Motor, only registered along with Create, has its own by hand. */
	private static Set<String> items() throws Exception {
		Set<String> ids = new TreeSet<>(Set.of("arc_motor"));
		try (Stream<Path> files = Files.list(Path.of("src/main/generated/assets/mcu/items"))) {
			files.forEach(file -> ids.add(file.getFileName().toString().replace(".json", "")));
		}
		return ids;
	}

	private static List<String> placed() {
		return Stream.of(McuTabs.HEROES, McuTabs.WORLD, McuTabs.LEFT_OUT.keySet()).flatMap(ids -> ids.stream()).toList();
	}

	@Test
	void everyItemHasItsPlace() throws Exception {
		Set<String> lost = items();
		placed().forEach(lost::remove);
		assertEquals(Set.of(), lost, "in neither tab of McuTabs, nor in LEFT_OUT");
	}

	@Test
	void andOnlyOne() {
		List<String> twice = new ArrayList<>(placed());
		new HashSet<>(twice).forEach(twice::remove);
		assertEquals(List.of(), twice);
	}

	@Test
	void nothingElseIsNamed() throws Exception {
		Set<String> unknown = new TreeSet<>(placed());
		unknown.removeAll(items());
		assertEquals(Set.of(), unknown);
	}

	@Test
	void whatIsLeftOutHasAReason() {
		McuTabs.LEFT_OUT.forEach((id, why) -> assertFalse(why.isBlank(), id));
	}
}
