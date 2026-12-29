package com.mcumod.phases.stark.jarvis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * Tells each trouble once, when it begins: not again until it has been over for a while, as some come and go all the time. What was already
 * wrong the first time a device is looked at is no news. No world here, unit-tested.
 */
final class Troubles {

	/** Looks in a row without it before a trouble is over. */
	static final int OVER = 10;

	private record Key(BlockPos at, Identifier what) {
	}

	/** @param at a device that has been looked at; what: is known to be wrong there */
	record Saved(BlockPos at, List<Identifier> what) {
		static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(BlockPos.CODEC.fieldOf("pos").forGetter(Saved::at),
				Identifier.CODEC.listOf().optionalFieldOf("what", List.of()).forGetter(Saved::what)).apply(i, Saved::new));
	}

	private final Set<BlockPos> seen = new HashSet<>();
	/** Those that have been told, and for how many looks they have not been there. */
	private final Map<Key, Integer> told = new LinkedHashMap<>();

	/** Not to be called for what cannot be seen: that changes nothing. @return what has just begun */
	List<Identifier> look(BlockPos at, Collection<Identifier> now) {
		boolean first = seen.add(at);
		List<Identifier> begun = new ArrayList<>();
		for (Identifier what : now) if (told.put(new Key(at, what), 0) == null && !first) begun.add(what);
		told.replaceAll((key, gone) -> key.at.equals(at) && !now.contains(key.what) ? gone + 1 : gone);
		told.values().removeIf(gone -> gone >= OVER);
		return begun;
	}

	/** Only these are still on the network. */
	void keep(Predicate<BlockPos> which) {
		seen.removeIf(which.negate());
		told.keySet().removeIf(key -> !which.test(key.at));
	}

	List<Saved> save() {
		return seen.stream().map(at -> new Saved(at, told.keySet().stream().filter(key -> key.at.equals(at)).map(Key::what).toList())).toList();
	}

	void load(List<Saved> saved) {
		seen.clear();
		told.clear();
		for (Saved one : saved) {
			seen.add(one.at);
			one.what.forEach(what -> told.put(new Key(one.at, what), 0));
		}
	}
}
