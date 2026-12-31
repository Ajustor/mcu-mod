package com.mcumod.core.suit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tick by tick, as a game with a bad line has seen it. */
class CaseClockTest {

	private static final String TONY = "Tony";

	/** An entity of the suitcase, as that game has it. */
	private static final class Seen extends CaseClock<String> {

		private final boolean storing;
		private int played;
		private boolean gone;

		private Seen(int played, boolean storing) {
			this.played = played;
			this.storing = storing;
		}

		@Override
		protected float played(float partial) {
			return played + partial;
		}

		@Override
		protected boolean isStoring() {
			return storing;
		}

		@Override
		protected boolean isGone() {
			return gone;
		}

		@Override
		protected boolean isNear(String player) {
			return true;
		}

		@Override
		protected boolean isWornBy(String player) {
			return player.equals(TONY);
		}

		@Override
		protected UUID id(String player) {
			return UUID.nameUUIDFromBytes(player.getBytes(StandardCharsets.UTF_8));
		}
	}

	private final List<Seen> all = new ArrayList<>();
	/** Where the clock was at each tick; -1 when there was nothing on them. */
	private final List<Float> shown = new ArrayList<>();
	private long now = 1000;
	private boolean ground = true;

	private Seen comes(int played, boolean storing) {
		Seen seen = new Seen(played, storing);
		all.add(seen);
		return seen;
	}

	/** One tick of the game: an entity counts its own as long as there is ground under it. */
	private void tick() {
		now++;
		if (ground) for (Seen seen : all) if (!seen.gone) seen.played++;
		if (!ground) for (Seen seen : all) if (seen.left() != null) seen.isLost(now);
		all.removeIf(seen -> seen.isOver(now));
		Seen on = CaseClock.of(all, TONY, now);
		shown.add(on == null ? -1f : on.ticks(0f, now));
	}

	private void ticks(int n) {
		for (int i = 0; i < n; i++) tick();
	}

	private void neverStepsBack() {
		float last = 0f;
		for (float at : shown) {
			if (at < 0f) continue;
			assertTrue(at >= last, "from " + last + " to " + at + " in " + shown);
			last = at;
		}
	}

	/** How many times it began to be seen on them. */
	private int times() {
		int n = 0;
		for (int i = 0; i < shown.size(); i++) if (shown.get(i) >= 0f && (i == 0 || shown.get(i - 1) < 0f)) n++;
		return n;
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void leftAloneItIsSeenOnceToItsEnd(boolean storing) {
		Seen seen = comes(0, storing);
		ticks(CaseSequence.LENGTH + CaseSequence.LINGER - 1);
		assertEquals(CaseSequence.LENGTH + CaseSequence.LINGER - 1, shown.getLast());
		seen.gone = true;
		ticks(10);
		assertEquals(-1f, shown.getLast());
		assertEquals(1, times());
		neverStepsBack();
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void itGoesOnWithoutItsEntityThenWithTheOneThatComesBackALittleBehind(boolean storing) {
		Seen first = comes(0, storing);
		ticks(20);
		first.gone = true;
		ground = false;
		ticks(20);
		ground = true;
		comes(36, storing);
		ticks(40);
		assertEquals(1, times());
		neverStepsBack();
	}

	/** Shown to its end while there was no ground, it is worn, or stored; two ticks later its entity is back for the last two of its 67 ticks. */
	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void whatWasShownToItsEndIsNotShownAgain(boolean storing) {
		Seen first = comes(0, storing);
		ticks(31);
		first.gone = true;
		ground = false;
		ticks(38);
		assertEquals(-1f, shown.getLast(), "over by then");
		ground = true;
		ticks(2);
		Seen second = comes(64, storing);
		ticks(2);
		second.gone = true;
		ticks(10);
		assertEquals(1, times(), shown.toString());
	}

	/** The same, but it comes back before the last piece is in its place: it is better seen than a suit in pieces. */
	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void itIsShownAgainAsLongAsSomethingIsStillToHappen(boolean storing) {
		Seen first = comes(0, storing);
		ticks(31);
		first.gone = true;
		ground = false;
		ticks(38);
		ground = true;
		comes(CaseSequence.LENGTH - 3, storing);
		tick();
		assertTrue(shown.getLast() >= 0f, shown.toString());
	}

	/** Its entity comes back at once, five ticks further, where there is no ground: it does not move; then that one is lost sight of too. */
	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void lostSightOfTwiceItDoesNotStepBack(boolean storing) {
		Seen first = comes(0, storing);
		ticks(26);
		first.gone = true;
		ground = false;
		Seen second = comes(31, storing);
		ticks(3);
		assertEquals(31f, shown.getLast());
		second.gone = true;
		ticks(10);
		neverStepsBack();
		assertEquals(1, times());
	}
}
