package com.mcumod.core.energy;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: the ground one sees instead of what this dome hides. */
public record DomeGroundPayload(BlockPos source, DomeGround ground) implements CustomPacketPayload {

	public static final Type<DomeGroundPayload> TYPE = new Type<>(McuMod.id("dome_ground"));
	public static final StreamCodec<ByteBuf, DomeGroundPayload> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, DomeGroundPayload::source,
			DomeGround.STREAM_CODEC, DomeGroundPayload::ground, DomeGroundPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
