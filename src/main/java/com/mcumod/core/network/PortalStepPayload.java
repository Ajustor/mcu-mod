package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * C2S: the player walked through a portal. Their own game moves them in the frame their eye crosses, as waiting for
 * the server would show; the server checks that it was possible.
 *
 * @param portal entity id of the end they went in by
 * @param to     where their feet are now, beyond the other end
 */
public record PortalStepPayload(int portal, Vec3 to, float yaw, float pitch) implements CustomPacketPayload {

	public static final Type<PortalStepPayload> TYPE = new Type<>(McuMod.id("portal_step"));
	public static final StreamCodec<ByteBuf, PortalStepPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, PortalStepPayload::portal,
			Vec3.STREAM_CODEC, PortalStepPayload::to,
			ByteBufCodecs.FLOAT, PortalStepPayload::yaw,
			ByteBufCodecs.FLOAT, PortalStepPayload::pitch,
			PortalStepPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
