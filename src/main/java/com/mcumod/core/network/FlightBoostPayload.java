package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: I hold the sprint key in the air, or no longer do. */
public record FlightBoostPayload(boolean held) implements CustomPacketPayload {

	public static final Type<FlightBoostPayload> TYPE = new Type<>(McuMod.id("flight_boost"));
	public static final StreamCodec<ByteBuf, FlightBoostPayload> CODEC = ByteBufCodecs.BOOL.map(FlightBoostPayload::new, FlightBoostPayload::held);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
