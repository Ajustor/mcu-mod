package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: the player used the "destinations" skill, show them their places. */
public record OpenDestinationsPayload() implements CustomPacketPayload {

	public static final Type<OpenDestinationsPayload> TYPE = new Type<>(McuMod.id("open_destinations"));
	public static final StreamCodec<ByteBuf, OpenDestinationsPayload> CODEC = StreamCodec.unit(new OpenDestinationsPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
