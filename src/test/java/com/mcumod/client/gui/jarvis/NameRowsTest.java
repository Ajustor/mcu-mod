package com.mcumod.client.gui.jarvis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.assistant.PlayerNames.Online;
import com.mcumod.client.config.Nicknames.Nicknamed;
import com.mcumod.client.gui.jarvis.NameRows.Row;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NameRowsTest {

	private static UUID id(int i) {
		return new UUID(0, i);
	}

	private static List<String> names(List<Row> rows) {
		return rows.stream().map(row -> (row.here() ? "" : "-") + row.name()).toList();
	}

	@Test
	void showsThoseWhoPlayThenThoseWhoHaveANickname() {
		List<Online> here = List.of(new Online(id(1), "steve"), new Online(id(2), "Alex"), new Online(id(3), "Zed"));
		List<Nicknamed> known = List.of(new Nicknamed(id(9), "Wanda", "W"), new Nicknamed(id(1), "steve", "S"), new Nicknamed(id(8), "Bruce", "B"));
		List<Row> rows = NameRows.lay(here, known, null, 0);
		assertEquals(List.of("Alex", "steve", "Zed", "-Bruce", "-Wanda"), names(rows));
		assertEquals(5 * NameRows.ROW, NameRows.height(rows, 0));
		assertEquals(2 * NameRows.ROW, NameRows.at(rows, id(3)).y());
		assertNull(NameRows.at(rows, id(4)));
	}

	@Test
	void makesRoomUnderTheOneThatIsOpen() {
		List<Online> here = List.of(new Online(id(1), "Steve"), new Online(id(2), "Alex"));
		List<Row> rows = NameRows.lay(here, List.of(), here.get(1), 0);
		assertTrue(rows.get(0).isOpen());
		assertFalse(rows.get(1).isOpen());
		assertEquals(NameRows.ROW + NameRows.OPEN, rows.get(1).y());
		// They leave while a nickname is being written.
		rows = NameRows.lay(here.subList(0, 1), List.of(), here.get(1), 0);
		assertEquals(List.of("Steve", "-Alex"), names(rows));
		assertTrue(rows.get(1).isOpen());
	}

	@Test
	void leavesRoomForWhatIsSaidAbove() {
		assertEquals(16, NameRows.height(NameRows.lay(List.of(), List.of(), null, 16), 16));
		assertEquals(16, NameRows.lay(List.of(), List.of(new Nicknamed(id(1), "Steve", "S")), null, 16).getFirst().y());
	}
}
