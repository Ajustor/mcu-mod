package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.phases.stark.jarvis.JarvisAlert;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * What a base has to say by itself: each thing once, and only to somebody. What goes wrong while nobody is there waits for them, if it is
 * still wrong by then. No world here, unit-tested.
 */
final class AlertBook {

	private record Key(Identifier what, BlockPos source) {
		static Key of(JarvisAlert alert) {
			return new Key(alert.what(), alert.source());
		}
	}

	private final Map<Key, JarvisAlert> waiting = new LinkedHashMap<>(), told = new LinkedHashMap<>();

	/** It has just begun. Not for what was told and never got clearly better since. */
	void begins(JarvisAlert alert) {
		Key key = Key.of(alert);
		if (!told.containsKey(key)) waiting.put(key, alert);
	}

	boolean isEmpty() {
		return waiting.isEmpty() && told.isEmpty();
	}

	/**
	 * What is to be said now, if somebody is there to hear it.
	 *
	 * @param stopped it is not so any more
	 * @param over    it is so much better that it would be news again
	 */
	List<JarvisAlert> toSay(boolean somebody, Predicate<JarvisAlert> stopped, Predicate<JarvisAlert> over) {
		told.values().removeIf(over);
		waiting.values().removeIf(stopped);
		if (!somebody) return List.of();
		List<JarvisAlert> now = new ArrayList<>(waiting.values());
		told.putAll(waiting);
		waiting.clear();
		return now;
	}
}
