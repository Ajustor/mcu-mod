package com.mcumod.core.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Who a player has become. Synced to ALL clients: others must see the arc reactor or the Hulk.
 *
 * @param paths       owned hero paths ({@code iron_man}, {@code soldier}...)
 * @param transformed currently transformed (Hulk)
 * @param valor       worthiness score, earned by fighting monsters, lost by hurting innocents
 */
public record HeroProfile(Set<String> paths, boolean transformed, int valor) {

	public static final String IRON_MAN = "iron_man";
	public static final HeroProfile NONE = new HeroProfile(Set.of(), false, 0);

	/** {@code iron_man} is the format of the first builds: a lone boolean. Still written, so both ways work. */
	public static final Codec<HeroProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("iron_man", false).forGetter(HeroProfile::ironMan),
			Codec.STRING.listOf().optionalFieldOf("paths", List.of()).forGetter(p -> List.copyOf(p.paths())),
			Codec.BOOL.optionalFieldOf("transformed", false).forGetter(HeroProfile::transformed),
			Codec.INT.optionalFieldOf("valor", 0).forGetter(HeroProfile::valor)
	).apply(i, (ironMan, paths, transformed, valor) -> {
		HeroProfile p = new HeroProfile(new HashSet<>(paths), transformed, valor);
		return ironMan ? p.with(IRON_MAN) : p;
	}));

	public static final StreamCodec<ByteBuf, HeroProfile> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.collection(HashSet::new, ByteBufCodecs.STRING_UTF8), p -> new HashSet<>(p.paths()),
			ByteBufCodecs.BOOL, HeroProfile::transformed,
			ByteBufCodecs.VAR_INT, HeroProfile::valor,
			HeroProfile::new);

	public HeroProfile {
		paths = Collections.unmodifiableSet(new HashSet<>(paths));
	}

	public boolean has(String path) {
		return paths.contains(path);
	}

	/** Arc reactor installed. */
	public boolean ironMan() {
		return has(IRON_MAN);
	}

	public HeroProfile with(String path) {
		Set<String> next = new HashSet<>(paths);
		next.add(path);
		return new HeroProfile(next, transformed, valor);
	}

	public HeroProfile without(String path) {
		Set<String> next = new HashSet<>(paths);
		next.remove(path);
		return new HeroProfile(next, transformed, valor);
	}

	public HeroProfile withTransformed(boolean value) {
		return new HeroProfile(paths, value, valor);
	}

	public HeroProfile withValor(int value) {
		return new HeroProfile(paths, transformed, Math.max(0, value));
	}
}
