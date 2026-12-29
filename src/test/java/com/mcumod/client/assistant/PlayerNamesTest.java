package com.mcumod.client.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mcumod.assistant.Someone;
import com.mcumod.client.assistant.PlayerNames.Online;
import com.mcumod.client.config.ClientSettings;
import com.mcumod.client.config.Nicknames;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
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

	/** Whoever is disguised is somebody else, for all that anybody can tell. */
	@Test
	void doesNotTellWhoIsDisguised() {
		UUID self = new UUID(0, 1);
		Online tony = new Online(self, "Tony"), vision = new Online(new UUID(0, 2), "Vision"), steve = new Online(new UUID(0, 3), "Steve"), bruce = new Online(new UUID(0, 4), "Bruce");
		Function<UUID, GameProfile> asSteve = id -> id.equals(vision.id()) ? new GameProfile(steve.id(), "Steve") : null;
		assertEquals(List.of(vision, bruce), PlayerNames.seen(List.of(tony, vision, bruce), id -> null, self));
		assertEquals(List.of(steve, bruce), PlayerNames.seen(List.of(tony, vision, bruce), asSteve, self), "Steve does not play here");
		assertEquals(List.of(steve, bruce), PlayerNames.seen(List.of(steve, tony, vision, bruce), asSteve, self), "or he does: once");
		assertEquals(List.of(bruce), PlayerNames.seen(List.of(tony, vision, bruce), id -> id.equals(vision.id()) ? new GameProfile(self, "Tony") : null, self), "never oneself");
		assertEquals(List.of(vision), PlayerNames.seen(List.of(tony, vision), id -> id.equals(self) ? new GameProfile(steve.id(), "Steve") : null, self), "nor when one is disguised");

		Nicknames nicknames = new ClientSettings().nicknames();
		nicknames.put(vision.id(), "Vision", "Robot", 0);
		nicknames.put(steve.id(), "Steve", "Captain", 0);
		assertEquals(List.of(new Someone("Steve", "Captain")), PlayerNames.spoken(PlayerNames.seen(List.of(tony, vision), asSteve, self), nicknames), "the nickname would tell too");
	}

	@Test
	void refusesWhatAlreadyMeansSomebodyElse() {
		UUID steve = new UUID(0, 1), tony = new UUID(0, 2), away = new UUID(0, 3);
		List<Online> here = List.of(new Online(steve, "Steve"), new Online(tony, "Tony2"));
		Nicknames nicknames = new ClientSettings().nicknames();
		nicknames.put(steve, "Steve", "Le patron", 0);
		nicknames.put(away, "Bruce", "Docteur", 0);
		assertEquals("Steve", PlayerNames.meant("le PATRON", tony, true, here, nicknames));
		assertEquals("Steve", PlayerNames.meant("steve", tony, true, here, nicknames));
		assertEquals("Bruce", PlayerNames.meant("Docteur", tony, true, here, nicknames), "somebody who is away");
		assertNull(PlayerNames.meant("Bruce", tony, true, here, nicknames), "the real name of somebody who is away is free");
		for (String same : List.of("Tony 2", "tony deux", "Tony-2")) assertEquals("Tony2", PlayerNames.meant(same, steve, true, here, nicknames), same);
		// One's own.
		assertNull(PlayerNames.meant("Le patron", steve, true, here, nicknames));
		assertNull(PlayerNames.meant("Steve", steve, true, here, nicknames));
	}
}
