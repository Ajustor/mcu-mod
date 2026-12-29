package com.mcumod.client.gui.jarvis;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaneTest {

	private long now;

	private Pane pane(int content) {
		Pane pane = new Pane();
		pane.place(10, 50, 280, 140);
		pane.content(content);
		return pane;
	}

	private int rest(Pane pane) {
		for (int i = 0; i < 100; i++) pane.step(now += 16);
		return pane.at();
	}

	@Test
	void itSlidesAndStopsAtTheEnds() {
		Pane pane = pane(1280);
		pane.step(now += 16);
		pane.by(60);
		assertEquals(0, pane.at());
		pane.step(now += 16);
		assertTrue(pane.at() > 0 && pane.at() < 60);
		assertEquals(60, rest(pane));
		pane.by(9999);
		assertEquals(1140, rest(pane));
		pane.by(-9999);
		assertEquals(0, rest(pane));
	}

	@Test
	void aShorterListNeverLeavesItBeyondTheEnd() {
		Pane pane = pane(1280);
		pane.by(9999);
		rest(pane);
		pane.content(200);
		assertEquals(60, pane.at());
		pane.content(20);
		assertEquals(0, pane.at());
		assertEquals(0, pane.most());
	}

	@Test
	void itShowsWhatItIsAskedTo() {
		Pane pane = pane(1280);
		pane.reveal(200, 80);
		assertEquals(140, rest(pane));
		pane.reveal(150, 20);
		assertEquals(140, rest(pane));
		pane.reveal(100, 20);
		assertEquals(100, rest(pane));
		pane.reveal(300, 400);
		assertEquals(300, rest(pane));
	}

	@Test
	void whatMovesUnderItIsFollowedAtOnce() {
		Pane pane = pane(1280);
		pane.by(100);
		rest(pane);
		int before = pane.screen(120);
		pane.follow(20);
		assertEquals(before, pane.screen(140));
	}

	@Test
	void onlyWhatShowsCanBeClicked() {
		Pane pane = pane(1280);
		assertTrue(pane.contains(10, 50));
		assertFalse(pane.contains(10, 49));
		assertFalse(pane.contains(10, 190));
		assertFalse(pane.contains(290, 60));
	}

	@Test
	void theMarkGoesFromEndToEnd() {
		Pane pane = pane(280);
		assertArrayEquals(new int[] {70, 0}, pane.mark());
		pane.by(999);
		rest(pane);
		assertArrayEquals(new int[] {70, 70}, pane.mark());
	}
}
