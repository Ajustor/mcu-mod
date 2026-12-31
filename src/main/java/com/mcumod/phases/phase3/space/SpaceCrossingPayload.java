package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * S2C: whoever flies by themselves goes to space, or back, right after this.
 *
 * @param shift from here to there, as far as the server knows
 */
public record SpaceCrossingPayload(Vec3 shift) implements CustomPacketPayload {

	public static final Type<SpaceCrossingPayload> TYPE = new Type<>(McuMod.id("space_crossing"));
	public static final StreamCodec<ByteBuf, SpaceCrossingPayload> CODEC = Vec3.STREAM_CODEC.map(SpaceCrossingPayload::new, SpaceCrossingPayload::shift);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
