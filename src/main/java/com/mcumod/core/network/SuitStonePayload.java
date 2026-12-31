package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: set that Infinity Stone in the Mark 85 one wears, or take it out. */
public record SuitStonePayload(int stone) implements CustomPacketPayload {

	public static final Type<SuitStonePayload> TYPE = new Type<>(McuMod.id("suit_stone"));
	public static final StreamCodec<ByteBuf, SuitStonePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SuitStonePayload::stone, SuitStonePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
