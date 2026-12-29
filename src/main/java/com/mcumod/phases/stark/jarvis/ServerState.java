package com.mcumod.phases.stark.jarvis;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How a server is doing. */
public enum ServerState {

	ON,
	/** Without current, on what it has kept: not for long. */
	RESERVE,
	OFF,
	/** An older server has this network: this one does nothing. */
	SECOND;

	public static final StreamCodec<ByteBuf, ServerState> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], ServerState::ordinal);

	/** It listens, reads and obeys. */
	public boolean works() {
		return this == ON || this == RESERVE;
	}

	public Component words() {
		return Component.translatable("message.mcu.jarvis_server.state." + name().toLowerCase(Locale.ROOT));
	}
}
