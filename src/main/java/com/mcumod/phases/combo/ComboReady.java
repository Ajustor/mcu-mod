package com.mcumod.phases.combo;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Something is ready there, for so many ticks. Only told to whoever prepared it and their friends: nobody else is to know.
 *
 * @param shown  see {@link ComboEffect.Shown}
 * @param entity whom it is on, or -1 for the place
 */
public record ComboReady(int shown, int entity, Vec3 at, int rgb, int ticks) implements CustomPacketPayload {

	public static final Type<ComboReady> TYPE = new Type<>(McuMod.id("combo_ready"));
	public static final StreamCodec<ByteBuf, ComboReady> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ComboReady::shown, ByteBufCodecs.INT, ComboReady::entity,
			Vec3.STREAM_CODEC, ComboReady::at, ByteBufCodecs.INT, ComboReady::rgb, ByteBufCodecs.VAR_INT, ComboReady::ticks, ComboReady::new);

	@Override
	public Type<ComboReady> type() {
		return TYPE;
	}
}
