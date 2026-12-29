package com.mcumod.phases.stark.jarvis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;

/**
 * What a server knows to be on its network, in the order it came. A cable that is cut and land that is not loaded look the same from here, a
 * device that is no longer reached: it is forgotten in the first case, and only out of sight in the second. No world here, unit-tested.
 */
final class Roster {

	/**
	 * @param via   the cable, or the server, it was joined to when it was last seen; itself for what cables join directly
	 * @param since for a server, when it was put there
	 * @param here  reached the last time somebody looked
	 */
	record Entry(DeviceKind kind, BlockPos pos, BlockPos via, String name, long since, boolean here) {

		/** Until somebody has looked, nothing is known to be there. */
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(DeviceKind.CODEC.fieldOf("kind").forGetter(Entry::kind), BlockPos.CODEC.fieldOf("pos").forGetter(Entry::pos),
				BlockPos.CODEC.fieldOf("via").forGetter(Entry::via), Codec.STRING.optionalFieldOf("name", "").forGetter(Entry::name), Codec.LONG.optionalFieldOf("since", 0L).forGetter(Entry::since))
				.apply(i, (kind, pos, via, name, since) -> new Entry(kind, pos, via, DeviceNames.clean(name), since, false)));

		Device device() {
			return new Device(kind, pos, name, here);
		}
	}

	/** What stands somewhere on the network. */
	record Found(DeviceKind kind, BlockPos via, String name, long since) {
	}

	private final Map<BlockPos, Entry> entries = new LinkedHashMap<>();
	private int left;

	List<Entry> entries() {
		return List.copyOf(entries.values());
	}

	/** Null if it knows of nothing there. */
	Entry at(BlockPos pos) {
		return entries.get(pos);
	}

	/** How many there was no room for. */
	int left() {
		return left;
	}

	void load(List<Entry> saved) {
		entries.clear();
		saved.forEach(entry -> entries.put(entry.pos(), entry));
	}

	/** The one whose name is that one, however it is written; null if none. */
	Entry named(String name) {
		String key = DeviceNames.key(name);
		return key.isEmpty() ? null : entries.values().stream().filter(entry -> entry.kind().isNamed() && DeviceNames.key(entry.name()).equals(key)).findFirst().orElse(null);
	}

	/**
	 * Those that were known come first: they keep their names and their places.
	 *
	 * @param found what is reached now, in the order it is to be taken in
	 * @param maybe whether something known that is not reached may still be on the network, out of sight
	 * @return those there that have to take another name, the one they had being taken
	 */
	Map<BlockPos, String> update(Map<BlockPos, Found> found, Predicate<Entry> maybe) {
		List<Entry> before = new ArrayList<>(entries.values());
		Map<BlockPos, String> renamed = new LinkedHashMap<>();
		Set<String> names = new HashSet<>();
		entries.clear();
		left = 0;
		for (Entry entry : before) {
			Found now = found.get(entry.pos());
			if (now != null && now.kind() == entry.kind()) keep(new Entry(entry.kind(), entry.pos(), now.via(), now.name(), now.since(), true), names, renamed);
			else if (now == null && maybe.test(entry)) keep(new Entry(entry.kind(), entry.pos(), entry.via(), entry.name(), entry.since(), false), names, renamed);
		}
		found.forEach((pos, one) -> {
			if (!entries.containsKey(pos) && !keep(new Entry(one.kind(), pos, one.via(), one.name(), one.since(), true), names, renamed)) left++;
		});
		return renamed;
	}

	private boolean keep(Entry entry, Set<String> names, Map<BlockPos, String> renamed) {
		if (entries.values().stream().filter(other -> entry.kind().isNamed() ? other.kind().isNamed() : other.kind() == entry.kind()).count() >= JarvisRules.DEVICES) return false;
		String name = entry.kind().isNamed() && !entry.name().isEmpty() ? DeviceNames.unique(entry.name(), names) : entry.name();
		if (!name.isEmpty()) names.add(DeviceNames.key(name));
		if (!name.equals(entry.name()) && entry.here()) renamed.put(entry.pos(), name);
		entries.put(entry.pos(), named(entry, name));
		return true;
	}

	private static Entry named(Entry entry, String name) {
		return new Entry(entry.kind(), entry.pos(), entry.via(), name, entry.since(), entry.here());
	}

	/** The one there has another name from now on. */
	void rename(BlockPos pos, String name) {
		entries.computeIfPresent(pos, (at, entry) -> named(entry, name));
	}

	/** Which of the servers it knows, itself included, has the network. One that is out of sight still counts. */
	JarvisRules.Claim holder(JarvisRules.Claim self) {
		List<JarvisRules.Claim> claims = new ArrayList<>(List.of(self));
		for (Entry entry : entries.values()) if (entry.kind() == DeviceKind.SERVER) claims.add(new JarvisRules.Claim(entry.pos(), entry.since()));
		return JarvisRules.oldest(claims);
	}
}
