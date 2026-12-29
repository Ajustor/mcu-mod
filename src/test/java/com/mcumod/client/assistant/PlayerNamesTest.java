package com.mcumod.client.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.assistant.Someone;
import com.mcumod.client.assistant.PlayerNames.Online;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.Nicknames;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Who may be named out loud. */
class PlayerNamesTest {

	@Test
	void hasNoMoreThanForty() {
		Nicknames nicknames = new ClientSettings().nicknames();
		List<Online> here = new ArrayList<>();
		for (int i = 0; i < 60; i++) here.add(new Online(new UUID(0, i), "Player" + (char) ('A' + i % 26) + i));
		nicknames.put(new UUID(0, 59), "Player59", "Le patron", 0);
		List<Someone> spoken = PlayerNames.spoken(here, nicknames);
		assertEquals(PlayerNames.MOST, spoken.size());
		assertEquals("Le patron", spoken.getFirst().nickname(), "whoever was given a nickname goes first");
		List<Someone> before = spoken;
		java.util.Collections.reverse(here);
		assertEquals(before, PlayerNames.spoken(here, nicknames), "whatever the order of the list");
		assertTrue(PlayerNames.spoken(List.of(), nicknames).isEmpty());
	}
}
