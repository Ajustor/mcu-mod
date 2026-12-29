package com.mcumod.compat.voicechat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

/** Whose voice is changed, and what is kept of whom. */
class HelmetVoicesTest {

	private static final UUID TONY = new UUID(0, 1), STEVE = new UUID(0, 2);

	private static short[] frame(int number) {
		short[] frame = new short[960];
		for (int i = 0; i < frame.length; i++) frame[i] = (short) (9000 * Math.sin(2 * Math.PI * 440 * (number * 960 + i) / 48000));
		return frame;
	}

	@Test
	void onlyWhoWearsOne() {
		HelmetVoices voices = new HelmetVoices();
		assertFalse(voices.heard(TONY, TONY, frame(0)));
		voices.wear(Map.of(TONY, Helmet.SUIT), 100);
		assertTrue(voices.heard(TONY, TONY, frame(1)));
		short[] his = frame(1);
		assertFalse(voices.heard(STEVE, STEVE, his));
		assertArrayEquals(frame(1), his);
		voices.wear(Map.of(TONY, Helmet.SUIT), 0);
		assertTrue(voices.heard(TONY, TONY, frame(2)), "on the way back");
		assertFalse(voices.heard(TONY, TONY, frame(3)));
	}

	@Test
	void forgottenOnceSilent() {
		HelmetVoices voices = new HelmetVoices();
		voices.wear(Map.of(TONY, Helmet.SUIT), 100);
		voices.heard(TONY, TONY, frame(0));
		voices.heard(STEVE, STEVE, frame(0));
		assertEquals(2, voices.kept());
		assertFalse(voices.heard(TONY, TONY, new short[0]));
		assertEquals(1, voices.kept());
		long now = System.nanoTime();
		voices.forget(now + 900_000_000L);
		assertEquals(1, voices.kept(), "not at once");
		voices.forget(now + 1_100_000_000L);
		assertEquals(0, voices.kept(), "gone without a word");
	}

	/** The game may look between the moment a voice is known and that of its first sound: over and over, on voices always new. */
	@Test
	void notForgottenAsItBegins() throws Exception {
		HelmetVoices voices = new HelmetVoices();
		voices.wear(Map.of(TONY, Helmet.SUIT), 100);
		Thread game = Thread.ofPlatform().daemon().start(() -> {
			while (!Thread.interrupted()) voices.wear(Map.of(TONY, Helmet.SUIT), 100);
		});
		try {
			for (int i = 0; i < 20000; i++) {
				UUID channel = new UUID(2, i);
				voices.heard(channel, TONY, new short[1]);
				assertEquals(1, voices.kept(), "voice " + i);
				voices.heard(channel, TONY, new short[0]);
			}
		} finally {
			game.interrupt();
			game.join();
		}
	}

	/** Several people on their own threads while the game goes on: each sounds as if they were alone. */
	@Test
	void eachOnTheirOwnThread() throws Exception {
		HelmetVoices alone = new HelmetVoices(), together = new HelmetVoices();
		int people = 8, frames = 200;
		Map<UUID, Helmet> worn = new java.util.HashMap<>();
		for (int i = 0; i < people; i++) worn.put(new UUID(1, i), Helmet.SUIT);
		alone.wear(worn, 100);
		together.wear(worn, 100);
		List<short[]> expected = new ArrayList<>();
		for (int n = 0; n < frames; n++) {
			short[] frame = frame(n);
			alone.heard(TONY, new UUID(1, 0), frame);
			expected.add(frame);
		}
		try (ExecutorService threads = Executors.newFixedThreadPool(people)) {
			List<Future<?>> all = new ArrayList<>();
			for (int i = 0; i < people; i++) {
				UUID who = new UUID(1, i);
				all.add(threads.submit(() -> {
					for (int n = 0; n < frames; n++) {
						short[] frame = frame(n);
						together.heard(who, who, frame);
						assertArrayEquals(expected.get(n), frame);
					}
				}));
			}
			for (int i = 0; i < 2000; i++) together.wear(worn, 100);
			for (Future<?> one : all) one.get();
		}
	}
}
