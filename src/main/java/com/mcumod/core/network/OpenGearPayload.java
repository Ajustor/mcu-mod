package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: open my hero equipment. */
public record OpenGearPayload() implements CustomPacketPayload {

	public static final OpenGearPayload INSTANCE = new OpenGearPayload();
	public static final Type<OpenGearPayload> TYPE = new Type<>(McuMod.id("open_gear"));
	public static final StreamCodec<ByteBuf, OpenGearPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
