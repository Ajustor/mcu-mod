package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: the Bifrost takes this player, let the colours rush past. */
public record BifrostTravelPayload() implements CustomPacketPayload {

	public static final Type<BifrostTravelPayload> TYPE = new Type<>(McuMod.id("bifrost_travel"));
	public static final StreamCodec<ByteBuf, BifrostTravelPayload> CODEC = StreamCodec.unit(new BifrostTravelPayload());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
