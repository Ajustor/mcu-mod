package com.mcumod.phases.side;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The side of a player.
 *
 * @param trust   what that side makes of them, never below zero; nothing for those who are on none
 * @param changed when they last chose one, in the time of the overworld; being cast out is no choice
 */
public record Allegiance(Side side, int trust, long changed) {

	/** So long ago that a day has passed since. */
	public static final long NEVER = Long.MIN_VALUE / 2;
	/** Whoever has never chosen: every player of an older world. */
	public static final Allegiance NONE = new Allegiance(Side.FREE, 0, NEVER);

	public static final Codec<Allegiance> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.xmap(Side::of, Side::id).optionalFieldOf("side", Side.FREE).forGetter(Allegiance::side),
			Codec.INT.optionalFieldOf("trust", 0).forGetter(Allegiance::trust),
			Codec.LONG.optionalFieldOf("changed", NEVER).forGetter(Allegiance::changed)).apply(i, Allegiance::new));

	public static final StreamCodec<ByteBuf, Allegiance> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8.map(Side::of, Side::id), Allegiance::side, ByteBufCodecs.VAR_INT, Allegiance::trust, ByteBufCodecs.VAR_LONG, Allegiance::changed, Allegiance::new);
}
