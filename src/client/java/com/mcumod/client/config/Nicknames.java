package com.mcumod.client.config;

import com.mcumod.phases.stark.jarvis.DeviceNames;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What this player calls others, for an assistant that would not hear their real name: only on this computer, no server is ever told. A part of
 * {@link ClientSettings}. No game here, unit-tested.
 */
public final class Nicknames {

	/** Players, at most: the one who was not met for the longest time makes room. */
	public static final int MOST = 64;

	/** As it is written in the file. */
	static final class Entry {
		private String nickname = "", name = "";
		/** Day of the last time they were both playing, counted from 1970. */
		private long met;
	}

	/** @param name what they were really called the last time */
	public record Nicknamed(UUID id, String name, String nickname) {
	}

	private final Map<String, Entry> entries;

	/** @param entries by UUID, those who were given one first come first */
	Nicknames(Map<String, Entry> entries) {
		this.entries = entries;
	}

	/** Without anything that does not show, on one line, and not too long. Empty if nothing that can be said is left. */
	public static String clean(String asked) {
		return DeviceNames.clean(asked, ClientSettings.MAX_NAME);
	}

	/** Empty for none. */
	public String of(UUID who) {
		return entries.get(who.toString()) instanceof Entry one ? one.nickname : "";
	}

	public List<Nicknamed> all() {
		List<Nicknamed> all = new ArrayList<>();
		entries.forEach((id, one) -> all.add(new Nicknamed(UUID.fromString(id), one.name, one.nickname)));
		return all;
	}

	/** @param nickname empty to forget it; day: {@link #met} today */
	public void put(UUID who, String name, String nickname, long day) {
		String clean = clean(nickname);
		if (clean.isEmpty()) {
			entries.remove(who.toString());
			return;
		}
		Entry one = entries.computeIfAbsent(who.toString(), id -> new Entry());
		one.nickname = clean;
		one.name = name;
		one.met = day;
		while (entries.size() > MOST) forgetOldest(who.toString());
	}

	private void forgetOldest(String but) {
		String oldest = null;
		for (Map.Entry<String, Entry> one : entries.entrySet()) if (!one.getKey().equals(but) && (oldest == null || one.getValue().met < entries.get(oldest).met)) oldest = one.getKey();
		entries.remove(oldest);
	}

	/** They are playing: what they are called now, and that they still do. @return whether there is anything new to save */
	public boolean met(UUID who, String name, long day) {
		if (!(entries.get(who.toString()) instanceof Entry one) || one.met == day && name.equals(one.name)) return false;
		one.name = name;
		one.met = day;
		return true;
	}

	/** What can be used of a file that was written by hand, which may hold or lack anything. */
	static Map<String, Entry> mended(Map<String, Entry> read) {
		Map<String, Entry> kept = new LinkedHashMap<>();
		if (read != null) read.forEach((id, one) -> {
			if (one == null || one.nickname == null || clean(one.nickname).isEmpty()) return;
			try {
				one.nickname = clean(one.nickname);
				if (one.name == null) one.name = "";
				kept.put(UUID.fromString(id).toString(), one);
			} catch (IllegalArgumentException e) {
				// Nobody's.
			}
		});
		Nicknames all = new Nicknames(kept);
		while (kept.size() > MOST) all.forgetOldest("");
		return kept;
	}
}
