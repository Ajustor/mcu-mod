package com.mcumod.phases.dormammu;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/** The short loop somebody is in, for everybody to see: where it starts, and since when, in game time. */
public record ShortLoop(double x, double y, double z, long since) {

	public static final StreamCodec<ByteBuf, ShortLoop> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, ShortLoop::x, ByteBufCodecs.DOUBLE, ShortLoop::y, ByteBufCodecs.DOUBLE, ShortLoop::z,
			ByteBufCodecs.VAR_LONG, ShortLoop::since, ShortLoop::new);

	public Vec3 at() {
		return new Vec3(x, y, z);
	}
}
