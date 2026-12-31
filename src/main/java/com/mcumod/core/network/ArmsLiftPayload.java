package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: I have jumped twice, and my mechanical arms carry me, or put me down. */
public record ArmsLiftPayload() implements CustomPacketPayload {

	public static final ArmsLiftPayload INSTANCE = new ArmsLiftPayload();
	public static final Type<ArmsLiftPayload> TYPE = new Type<>(McuMod.id("arms_lift"));
	public static final StreamCodec<ByteBuf, ArmsLiftPayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
