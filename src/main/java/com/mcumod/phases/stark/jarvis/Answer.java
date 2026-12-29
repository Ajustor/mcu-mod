package com.mcumod.phases.stark.jarvis;

import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What came of something asked of a server. */
public enum Answer {

	DONE,
	/** It was so before. */
	ALREADY,
	NOT_ALLOWED,
	/** They are neither near one of its speakers nor within reach of it. */
	TOO_FAR,
	/** The server has no current left. */
	NO_CURRENT,
	/** An older server has this network. */
	SECOND,
	/** Its land is not loaded: it was not done. */
	NOT_LOADED,
	/** There is no such thing on the network. */
	GONE,
	/** Another one has that name; nobody could say that one. */
	NAME_TAKEN, NAME_BAD,
	/** There is no such player here, or they are on the list already, or it is full. */
	NOBODY, KNOWN, FULL;

	public static final StreamCodec<ByteBuf, Answer> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Answer::ordinal);

	public boolean isDone() {
		return this == DONE || this == ALREADY;
	}

	public Component words() {
		return Component.translatable("message.mcu.jarvis_server.answer." + name().toLowerCase(Locale.ROOT));
	}
}
