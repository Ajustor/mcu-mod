package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: what I begin as, a hero path or nothing. Only heard from those who were asked. */
public record ChooseStartPayload(String path) implements CustomPacketPayload {

	public static final Type<ChooseStartPayload> TYPE = new Type<>(McuMod.id("choose_start"));
	public static final StreamCodec<ByteBuf, ChooseStartPayload> CODEC =
			ByteBufCodecs.stringUtf8(64).map(ChooseStartPayload::new, ChooseStartPayload::path);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
