package com.mcumod.client.assistant.voice;

import com.mcumod.assistant.Someone;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Which players the microphone expects to hear about. What it listens for is only made again when a word is missing, and once nobody has come for a
 * moment: a whole server that joins is one change. Those who leave stay in it until then, which harms nobody: nothing is done to who is not there.
 * No game here, unit-tested.
 */
final class Expected {

	/** Ticks without another newcomer. */
	static final int SETTLE = 40;

	private List<Someone> players = List.of();
	private Set<String> words = Set.of(), missing = Set.of();
	private boolean french;
	private int calm;

	/** Those to listen for. It is the same list for as long as it needs no other. */
	List<Someone> players() {
		return players;
	}

	/** @param here all those who can be named now; ticks since the last time */
	void tick(List<Someone> here, boolean french, int ticks) {
		Set<String> all = new HashSet<>();
		for (Someone one : here) all.addAll(one.spoken(french, word -> false));
		Set<String> now = new HashSet<>(all);
		now.removeAll(words);
		calm = now.equals(missing) ? calm + ticks : 0;
		missing = now;
		// In another language, the microphone opens again anyway.
		if (french == this.french && (missing.isEmpty() || calm < SETTLE)) return;
		players = List.copyOf(here);
		words = all;
		missing = Set.of();
		calm = 0;
		this.french = french;
	}
}
