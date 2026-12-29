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
 * @param who   the player who was named, {@link Understanding#ME}, or empty for whoever is looked at
 * @param seen  entity id of whoever is looked at, or -1
 */
public record OrderPayload(String order, String suit, String who, int seen) implements CustomPacketPayload {

	/** Characters, at most: any word may have been typed instead of a name. */
	public static final int MAX_WHO = 32;
	public static final Type<OrderPayload> TYPE = new Type<>(McuMod.id("assistant_order"));
	public static final StreamCodec<ByteBuf, OrderPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.stringUtf8(32), OrderPayload::order,
			ByteBufCodecs.stringUtf8(16), OrderPayload::suit,
			ByteBufCodecs.stringUtf8(MAX_WHO), OrderPayload::who,
			ByteBufCodecs.VAR_INT, OrderPayload::seen,
			OrderPayload::new);

	public OrderPayload(String order, String suit) {
		this(order, suit, "", -1);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
