package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: open or close my helmet. */
public record ToggleHelmetPayload() implements CustomPacketPayload {

	public static final ToggleHelmetPayload INSTANCE = new ToggleHelmetPayload();
	public static final Type<ToggleHelmetPayload> TYPE = new Type<>(McuMod.id("toggle_helmet"));
	public static final StreamCodec<ByteBuf, ToggleHelmetPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
