package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: a newcomer, let them choose what they begin as. */
public record OpenStartPayload() implements CustomPacketPayload {

	public static final OpenStartPayload INSTANCE = new OpenStartPayload();
	public static final Type<OpenStartPayload> TYPE = new Type<>(McuMod.id("open_start"));
	public static final StreamCodec<ByteBuf, OpenStartPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
