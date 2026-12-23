package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** S2C: no portal shows this dimension to the player any more. */
public record PortalWorldClosePayload(Identifier dimension) implements CustomPacketPayload {

	public static final Type<PortalWorldClosePayload> TYPE = new Type<>(McuMod.id("portal_world_close"));
	public static final StreamCodec<ByteBuf, PortalWorldClosePayload> CODEC =
			Identifier.STREAM_CODEC.map(PortalWorldClosePayload::new, PortalWorldClosePayload::dimension);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
