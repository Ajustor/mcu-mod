package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: step 4 of the pipeline. "Entity {@code casterId} successfully cast {@code abilityId}". Clients play the
 * matching particles / sound / recoil animation. Purely cosmetic: never trusted for gameplay.
 */
public record CastEventPayload(int casterId, String abilityId, int slot) implements CustomPacketPayload {

	public static final Type<CastEventPayload> TYPE = new Type<>(McuMod.id("cast_event"));
	public static final StreamCodec<ByteBuf, CastEventPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, CastEventPayload::casterId,
			ByteBufCodecs.STRING_UTF8, CastEventPayload::abilityId,
			ByteBufCodecs.VAR_INT, CastEventPayload::slot,
			CastEventPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
