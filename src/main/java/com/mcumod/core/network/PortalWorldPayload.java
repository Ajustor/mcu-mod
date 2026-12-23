package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** S2C: game packets ({@link WorldPackets}) about a dimension the player is not in, but sees through a portal. */
public record PortalWorldPayload(Identifier dimension, List<byte[]> packets) implements CustomPacketPayload {

	public static final Type<PortalWorldPayload> TYPE = new Type<>(McuMod.id("portal_world"));
	public static final StreamCodec<ByteBuf, PortalWorldPayload> CODEC = StreamCodec.composite(
			Identifier.STREAM_CODEC, PortalWorldPayload::dimension,
			ByteBufCodecs.BYTE_ARRAY.apply(ByteBufCodecs.list()), PortalWorldPayload::packets,
			PortalWorldPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
