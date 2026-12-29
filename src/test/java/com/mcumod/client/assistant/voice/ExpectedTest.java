package com.mcumod.client.assistant.voice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mcumod.assistant.Someone;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** How seldom the ear is made again while players come and go. */
class ExpectedTest {

	private static List<Someone> players(String... names) {
		return Arrays.stream(names).map(name -> new Someone(name, "")).toList();
	}

	/** How many times it had to be. */
	private static int pass(Expected expected, List<Someone> here, int ticks) {
		int times = 0;
		for (int i = 0; i < ticks; i += 10) {
			List<Someone> before = expected.players();
			expected.tick(here, true, 10);
			if (expected.players() != before) times++;
		}
		return times;
	}

	@Test
	void waitsUntilNobodyElseComes() {
		Expected expected = new Expected();
		pass(expected, List.of(), 10); // the language
		int times = 0;
		String[] all = {"Alex", "Steve", "Tony", "Bruce", "Peter"};
		for (int i = 1; i <= all.length; i++) times += pass(expected, players(Arrays.copyOf(all, i)), 30);
		assertEquals(0, times);
		assertEquals(1, pass(expected, players(all), 200));
		assertEquals(5, expected.players().size());
	}

	@Test
	void doesNothingForThoseWhoLeaveOrComeBack() {
		Expected expected = new Expected();
		assertEquals(1, pass(expected, players("Alex", "Steve", "DarkWolf"), 200));
		assertEquals(0, pass(expected, players("Alex"), 200));
		assertEquals(0, pass(expected, players("Alex", "Steve"), 200));
		assertEquals(0, pass(expected, players("Alex", "Dark", "Wolf"), 200), "both words are expected already");
		assertEquals(1, pass(expected, players("Alex", "Tony"), 200));
		assertEquals(players("Alex", "Tony"), expected.players(), "only then are the others forgotten");
		assertEquals(1, pass(expected, players("Alex", "Steve"), 200));
	}

	@Test
	void followsANickname() {
		Expected expected = new Expected();
		pass(expected, players("xX_z0rg_Xx"), 200);
		assertEquals(1, pass(expected, List.of(new Someone("xX_z0rg_Xx", "Gérard")), 200));
		assertEquals("Gérard", expected.players().getFirst().nickname());
	}

	@Test
	void changesLanguageAtOnce() {
		Expected expected = new Expected();
		pass(expected, players("Tony42"), 200);
		List<Someone> before = expected.players();
		expected.tick(players("Tony42"), false, 10);
		assertNotSame(before, expected.players());
		before = expected.players();
		for (int i = 0; i < 20; i++) expected.tick(players("Tony42"), false, 10);
		assertSame(before, expected.players());
	}
}
