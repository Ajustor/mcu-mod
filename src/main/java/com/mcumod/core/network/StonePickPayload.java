package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: that Infinity Stone is the one in use from now on; or {@link #SNAP}, or {@link #OPEN_FINGERS}. */
public record StonePickPayload(int stone) implements CustomPacketPayload {

	/** Not stones: the six together, and the end of that before it is done. */
	public static final int SNAP = 6, OPEN_FINGERS = 7;
	/** Of Vision: what he does by himself, without his stone; of the Hexarch, Vision again. And the Hexarch, for who was Ultron before. */
	public static final int BODY = 8, HEXARCH = 9;

	public static final Type<StonePickPayload> TYPE = new Type<>(McuMod.id("stone_pick"));
	public static final StreamCodec<ByteBuf, StonePickPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, StonePickPayload::stone, StonePickPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
