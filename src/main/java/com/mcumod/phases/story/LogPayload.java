package com.mcumod.phases.story;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: the pages kept in a machine, to read. @param place whose: {@code log.mcu.<place>} is their text */
public record LogPayload(String place) implements CustomPacketPayload {

	public static final Type<LogPayload> TYPE = new Type<>(McuMod.id("story_log"));
	public static final StreamCodec<ByteBuf, LogPayload> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, LogPayload::place, LogPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
