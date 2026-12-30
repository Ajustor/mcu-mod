package com.mcumod.phases.loki;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A double comes, or leaves, since that time of the game. */
public record Ripple(long since, boolean leaving) {

	public static final StreamCodec<ByteBuf, Ripple> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, Ripple::since, ByteBufCodecs.BOOL, Ripple::leaving, Ripple::new);

	/** How much of it is there, 0 to 1. */
	public float progress(double now) {
		float t = (float) Math.clamp((now - since) / LokiPathRules.RIPPLE, 0, 1);
		return leaving ? 1 - t : t;
	}
}
