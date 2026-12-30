package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S: the player has settled in another world, and nothing of theirs goes on in the one they have left any more. */
public record PortalWorldLeftPayload(Identifier dimension) implements CustomPacketPayload {

	public static final Type<PortalWorldLeftPayload> TYPE = new Type<>(McuMod.id("portal_world_left"));
	public static final StreamCodec<ByteBuf, PortalWorldLeftPayload> CODEC =
			Identifier.STREAM_CODEC.map(PortalWorldLeftPayload::new, PortalWorldLeftPayload::dimension);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
