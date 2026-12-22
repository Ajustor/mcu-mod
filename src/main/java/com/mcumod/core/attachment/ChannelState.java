package com.mcumod.core.attachment;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Held ability a player is currently channelling, for every client to draw it (flames, beam, mandala).
 *
 * @param ability ability id, "" = none
 * @param start   game time of the start
 */
public record ChannelState(String ability, long start) {

	public static final ChannelState NONE = new ChannelState("", 0L);

	public static final StreamCodec<ByteBuf, ChannelState> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChannelState::ability,
			ByteBufCodecs.VAR_LONG, ChannelState::start,
			ChannelState::new);

	public boolean isActive() {
		return !ability.isEmpty();
	}
}
