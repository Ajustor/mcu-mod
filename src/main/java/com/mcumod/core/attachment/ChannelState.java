package com.mcumod.core.attachment;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Held ability a player is currently channelling, for every client to draw it (flames, beam, mandala).
 *
 * @param ability ability id, "" = none
 * @param start   game time of the start
 * @param form    how this player does it, see {@code PlayerAbility.form}: their skills are only sent to themselves
 */
public record ChannelState(String ability, long start, int form) {

	public static final ChannelState NONE = new ChannelState("", 0L, 0);

	public static final StreamCodec<ByteBuf, ChannelState> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, ChannelState::ability,
			ByteBufCodecs.VAR_LONG, ChannelState::start,
			ByteBufCodecs.VAR_INT, ChannelState::form,
			ChannelState::new);

	public boolean isActive() {
		return !ability.isEmpty();
	}
}
