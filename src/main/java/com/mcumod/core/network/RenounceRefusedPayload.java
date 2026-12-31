package com.mcumod.core.network;

import com.mcumod.McuMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: that power cannot be given up now, for the screen that asked. Nothing is sent when it can: it is gone. */
public record RenounceRefusedPayload(String path, Component why) implements CustomPacketPayload {

	public static final Type<RenounceRefusedPayload> TYPE = new Type<>(McuMod.id("renounce_refused"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RenounceRefusedPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(64), RenounceRefusedPayload::path,
			ComponentSerialization.TRUSTED_STREAM_CODEC, RenounceRefusedPayload::why,
			RenounceRefusedPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
