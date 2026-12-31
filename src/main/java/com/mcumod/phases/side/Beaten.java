package com.mcumod.phases.side;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** Which players of the other side somebody has beaten in one day: each is worth something once. */
public record Beaten(long day, Set<UUID> who) {

	public static final Beaten NOBODY = new Beaten(0, Set.of());

	public static final Codec<Beaten> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.LONG.optionalFieldOf("day", 0L).forGetter(Beaten::day),
			UUIDUtil.CODEC.listOf().<Set<UUID>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("who", Set.of()).forGetter(Beaten::who)).apply(i, Beaten::new));

	public Beaten {
		who = Set.copyOf(who);
	}

	/** @return the same if they were beaten that day already */
	public Beaten beat(UUID one, long today) {
		if (today == day && who.contains(one)) return this;
		Set<UUID> all = new HashSet<>(today == day ? who : Set.of());
		all.add(one);
		return new Beaten(today, all);
	}
}
