package com.mcumod.compat.voicechat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Who speaks from a closed helmet. The game says who wears what, once a tick; the voice chat brings the voices, each on a thread
 * of its own, which therefore never look at the game themselves. No voice chat here: it may not be there.
 */
public final class HelmetVoices {

	public static final HelmetVoices HERE = new HelmetVoices();

	/** Whoever was not heard for that long starts anew, in nanoseconds. The word that they are done may get lost. */
	private static final long SILENT = 1_000_000_000L;

	/** @param strength in percent */
	private record Worn(Map<UUID, Helmet> helmets, int strength) {
	}

	private static final class Voice {
		final HelmetFilter filter = new HelmetFilter();
		/** From the start: a tick may come before its first piece of sound is done. */
		volatile long heard = System.nanoTime();
	}

	private volatile Worn worn = new Worn(Map.of(), 0);
	private final Map<UUID, Voice> voices = new ConcurrentHashMap<>();

	/** From the game: the closed helmets, by who wears them. Whoever left or fell silent is forgotten. */
	public void wear(Map<UUID, Helmet> helmets, int strength) {
		worn = new Worn(Map.copyOf(helmets), strength);
		forget(System.nanoTime());
	}

	void forget(long now) {
		voices.values().removeIf(voice -> now - voice.heard > SILENT);
	}

	/**
	 * From the voice chat, on any thread. Changes the samples in place.
	 *
	 * @param channel what it comes through: one after the other, and in order
	 * @param samples none at the end of what was said
	 * @return false if they were left exactly as they came
	 */
	public boolean heard(UUID channel, UUID speaker, short[] samples) {
		if (samples.length == 0) {
			voices.remove(channel);
			return false;
		}
		Worn now = worn;
		Voice voice = voices.computeIfAbsent(channel, c -> new Voice());
		voice.heard = System.nanoTime();
		return voice.filter.process(samples, now.helmets.get(speaker), now.strength);
	}

	/** Voices kept in mind. */
	int kept() {
		return voices.size();
	}
}
