package com.mcumod.phases.story;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: no more reminder on my screen, or again. */
public record QuietPayload(boolean quiet) implements CustomPacketPayload {

	public static final Type<QuietPayload> TYPE = new Type<>(McuMod.id("story_quiet"));
	public static final StreamCodec<ByteBuf, QuietPayload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, QuietPayload::quiet, QuietPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
