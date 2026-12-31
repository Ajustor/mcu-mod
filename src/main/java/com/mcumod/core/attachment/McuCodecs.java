package com.mcumod.core.attachment;

import com.mcumod.core.abilities.CooldownTracker;
import com.mcumod.core.abilities.ResourcePool;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import com.mcumod.core.progression.HeroProgress;
import com.mcumod.core.progression.Serum;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Save (Codec) and network (StreamCodec) formats of the core records. Keyed by string ids: save-stable. */
public final class McuCodecs {

	private McuCodecs() {
	}

	public static final Codec<ResourcePool> RESOURCE_POOL = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("values").forGetter(ResourcePool::values),
			Codec.STRING.listOf().xmap(l -> (Set<String>) new HashSet<>(l), List::copyOf)
					.fieldOf("enabled").forGetter(ResourcePool::enabled)
	).apply(i, ResourcePool::new));

	public static final StreamCodec<ByteBuf, ResourcePool> RESOURCE_POOL_STREAM = StreamCodec.composite(
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT), p -> new HashMap<>(p.values()),
			ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.STRING_UTF8), p -> new HashSet<>(p.enabled()),
			ResourcePool::new);

	/** Abilities that left the keys, and what a key that had them does since: nothing chosen, or what is left of them. */
	private static final Map<String, String> OFF_THE_KEYS = Map.of("mcu:hover_assist", "", "mcu:shield_throw_basic", "", "mcu:mjolnir_throw", "mcu:mjolnir_call");

	public static final Codec<HeroProgress> HERO_PROGRESS = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("xp", Map.of()).forGetter(HeroProgress::xp),
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("ranks", Map.of()).forGetter(HeroProgress::ranks),
			Codec.STRING.listOf().optionalFieldOf("loadout", List.of()).forGetter(HeroProgress::loadout),
			Codec.STRING.listOf().optionalFieldOf("known", List.of()).forGetter(p -> List.copyOf(p.known())),
			Serum.CODEC.optionalFieldOf("serum", Serum.ERSKINE).forGetter(HeroProgress::serum)
	).apply(i, (xp, ranks, loadout, known, serum) -> new HeroProgress(xp, ranks,
			loadout.stream().map(id -> OFF_THE_KEYS.getOrDefault(id, id)).toList(), new LinkedHashSet<>(known), serum)));

	public static final StreamCodec<ByteBuf, HeroProgress> HERO_PROGRESS_STREAM = StreamCodec.composite(
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), p -> new HashMap<>(p.xp()),
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), p -> new HashMap<>(p.ranks()),
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), HeroProgress::loadout,
			ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.STRING_UTF8), p -> new HashSet<>(p.known()),
			ByteBufCodecs.STRING_UTF8.map(Serum::byId, Serum::id), HeroProgress::serum,
			HeroProgress::new);

	public static final Codec<CooldownTracker> COOLDOWNS =
			Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(CooldownTracker::new, CooldownTracker::readyAt);

	public static final StreamCodec<ByteBuf, CooldownTracker> COOLDOWNS_STREAM =
			ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_LONG)
					.map(CooldownTracker::new, c -> new HashMap<>(c.readyAt()));
}
