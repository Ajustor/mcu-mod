package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: call that part of the Mark 42, or of the suit of nanites, or send it off. */
public record SuitPartPayload(int part, boolean nano) implements CustomPacketPayload {

	public static final Type<SuitPartPayload> TYPE = new Type<>(McuMod.id("suit_part"));
	public static final StreamCodec<ByteBuf, SuitPartPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SuitPartPayload::part, ByteBufCodecs.BOOL, SuitPartPayload::nano, SuitPartPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
