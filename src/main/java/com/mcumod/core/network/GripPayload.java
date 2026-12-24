package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: my hands stick to a wall (1), to a ceiling (2), to a line by the feet (3) or to nothing (0). Checked by the server. */
public record GripPayload(int surface) implements CustomPacketPayload {

	public static final Type<GripPayload> TYPE = new Type<>(McuMod.id("grip"));
	public static final StreamCodec<ByteBuf, GripPayload> CODEC = ByteBufCodecs.VAR_INT.map(GripPayload::new, GripPayload::surface);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
