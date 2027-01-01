package com.mcumod.phases.chaos;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: they have jumped twice. */
public record ChaosGlidePayload() implements CustomPacketPayload {

	public static final ChaosGlidePayload INSTANCE = new ChaosGlidePayload();
	public static final Type<ChaosGlidePayload> TYPE = new Type<>(McuMod.id("chaos_glide"));
	public static final StreamCodec<ByteBuf, ChaosGlidePayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<ChaosGlidePayload> type() {
		return TYPE;
	}
}
