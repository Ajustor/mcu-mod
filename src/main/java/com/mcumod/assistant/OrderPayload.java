package com.mcumod.assistant;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * C2S: what the player asked their assistant. Only the wish: the server checks and decides.
 *
 * @param order {@link Order#id()}
 * @param suit  the suit named, {@code mark7}, or empty
 */
public record OrderPayload(String order, String suit) implements CustomPacketPayload {

	public static final Type<OrderPayload> TYPE = new Type<>(McuMod.id("assistant_order"));
	public static final StreamCodec<ByteBuf, OrderPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(32), OrderPayload::order,
			ByteBufCodecs.stringUtf8(16), OrderPayload::suit,
			OrderPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
