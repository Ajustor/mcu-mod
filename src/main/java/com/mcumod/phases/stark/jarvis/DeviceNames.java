package com.mcumod.phases.stark.jarvis;

import com.mcumod.assistant.Sound;
import java.util.Set;

/** The names players give to relays and sensors. No world here, unit-tested. */
public final class DeviceNames {

	/** Characters, at most. */
	public static final int LENGTH = 32;

	private DeviceNames() {
	}

	/** Without formatting codes or anything that does not show, on one line, and not too long. Empty if nothing that can be said is left. */
	public static String clean(String asked) {
		return clean(asked, LENGTH);
	}

	/** @param length characters, at most */
	public static String clean(String asked, int length) {
		String name = cut(asked.replaceAll("[\\s\\p{Z}]+", " ").replaceAll("\\p{C}", "").replaceAll("§.?", "").replaceAll(" +", " ").strip(), length);
		return key(name).isEmpty() ? "" : name;
	}

	/** Two names with the same key are the same one: nobody hears capitals, accents or signs. Empty for a name nobody could say. */
	public static String key(String name) {
		return Sound.plain(name).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
	}

	/** That name, or the first that is free of those with a number after it. @param taken their keys */
	public static String unique(String name, Set<String> taken) {
		String base = name.replaceFirst(" \\d{1,3}$", ""), free = name;
		for (int i = 2; taken.contains(key(free)); i++) {
			String end = " " + i;
			free = cut(base, LENGTH - end.length()) + end;
		}
		return free;
	}

	/** Never in the middle of a character. */
	private static String cut(String name, int length) {
		if (name.length() <= length) return name;
		return name.substring(0, Character.isHighSurrogate(name.charAt(length - 1)) ? length - 1 : length).strip();
	}
}
