package com.mcumod.client.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.client.assistant.Assistant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** What other players are called here, and the file it is kept in. */
class NicknamesTest {

	private static UUID id(int i) {
		return new UUID(0, i);
	}

	private static ClientSettings read(String... nicknames) {
		return ClientSettings.read("{\"volume\": 35, \"nicknames\": {" + String.join(", ", nicknames) + "}}");
	}

	@Test
	void isKeptInTheFile() {
		ClientSettings settings = new ClientSettings();
		settings.assistant = Assistant.KAREN;
		settings.nicknames().put(id(1), "xX_z0rg_Xx", "  Gérard ", 20000);
		settings.nicknames().put(id(2), "Steve", "Le patron", 20001);
		ClientSettings read = ClientSettings.read(settings.written());
		assertEquals(Assistant.KAREN, read.assistant);
		assertEquals(List.of(new Nicknames.Nicknamed(id(1), "xX_z0rg_Xx", "Gérard"), new Nicknames.Nicknamed(id(2), "Steve", "Le patron")), read.nicknames().all());
		assertEquals("Gérard", read.nicknames().of(id(1)));
		assertEquals("", read.nicknames().of(id(3)));
		assertEquals(settings.written(), read.written());
	}

	@Test
	void isForgottenWhenEmpty() {
		Nicknames all = new ClientSettings().nicknames();
		all.put(id(1), "Steve", "Le patron", 1);
		for (String nothing : List.of("", "   ", "!!!", "§")) {
			all.put(id(1), "Steve", nothing, 1);
			assertEquals(List.of(), all.all(), nothing);
			all.put(id(1), "Steve", "Le patron", 1);
		}
		all.put(id(1), "Steve", "Capitaine", 1);
		assertEquals("Capitaine", all.of(id(1)));
		assertEquals(1, all.all().size());
	}

	@Test
	void isNoLongerThanTheField() {
		assertEquals(24, Nicknames.clean("a".repeat(60)).length());
		assertEquals("Le patron", Nicknames.clean("\tLe\n  patron§c\u200B"));
	}

	@Test
	void makesRoomByForgettingWhoWasNotMetForLongest() {
		Nicknames all = new ClientSettings().nicknames();
		for (int i = 0; i < Nicknames.MOST; i++) all.put(id(i), "Player" + i, "Surnom " + i, 100 + i);
		assertEquals(Nicknames.MOST, all.all().size());
		assertTrue(all.met(id(0), "Renamed", 500));
		assertFalse(all.met(id(0), "Renamed", 500), "nothing new to save");
		assertFalse(all.met(id(999), "Stranger", 500));
		all.put(id(100), "New", "Nouveau", 50);
		assertEquals(Nicknames.MOST, all.all().size());
		assertEquals("Nouveau", all.of(id(100)), "whoever has just been given one stays");
		assertEquals("Surnom 0", all.of(id(0)));
		assertEquals("", all.of(id(1)));
		assertEquals("Surnom 2", all.of(id(2)));
		assertEquals("Renamed", all.all().getFirst().name());
	}

	/** Whatever is in it, the other settings are not lost. */
	@Test
	void takesAFileWrittenByHand() {
		ClientSettings read = read("\"nobody\": {\"nickname\": \"A\"}", "\"00000000-0000-0000-0000-000000000001\": {\"nickname\": \"  Gérard  \"}", "\"00000000-0000-0000-0000-000000000002\": null",
				"\"00000000-0000-0000-0000-000000000003\": {\"nickname\": null, \"name\": \"Steve\"}", "\"00000000-0000-0000-0000-000000000004\": {\"name\": \"Alex\"}",
				"\"00000000-0000-0000-0000-000000000005\": {\"nickname\": \"" + "b".repeat(50) + "\", \"name\": null, \"met\": -4}");
		assertEquals(35, read.volume);
		assertEquals(List.of(new Nicknames.Nicknamed(id(1), "", "Gérard"), new Nicknames.Nicknamed(id(5), "", "b".repeat(24))), read.nicknames().all());
		assertEquals(List.of(), ClientSettings.read("{\"volume\": 35, \"nicknames\": null}").nicknames().all());
		assertEquals(List.of(), ClientSettings.read("{\"volume\": 35}").nicknames().all());
		String[] many = new String[200];
		for (int i = 0; i < many.length; i++) many[i] = "\"" + id(i) + "\": {\"nickname\": \"N" + i + "\", \"met\": " + i + "}";
		List<Nicknames.Nicknamed> kept = read(many).nicknames().all();
		assertEquals(Nicknames.MOST, kept.size());
		assertEquals("N199", kept.getLast().nickname());
	}
}
