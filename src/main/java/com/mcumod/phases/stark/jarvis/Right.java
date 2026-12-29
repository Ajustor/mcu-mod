package com.mcumod.phases.stark.jarvis;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What somebody may ask of a base. Whose suits answer is another matter: see {@link JarvisRules#commandsSuits}. */
public enum Right {

	/** Nothing at all: they are not even heard. */
	NONE,
	/** Commands the relays and asks for the state of the base. */
	COMMAND,
	/** Names things, sets the relays, picks the assistant and says who may command. */
	MANAGE;

	public static final StreamCodec<ByteBuf, Right> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(i -> values()[Math.clamp(i, 0, values().length - 1)], Right::ordinal);

	public boolean mayCommand() {
		return this != NONE;
	}

	public boolean mayManage() {
		return this == MANAGE;
	}
}
