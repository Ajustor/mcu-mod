package com.mcumod.core.energy;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A section of a dome that has given way: an arch, from the ground up, through which anything goes. There is at most one on a level. It is
 * never saved: whoever opened it opens it again.
 *
 * @param source of the dome it is in
 * @param turn   which way it looks from the middle, in radians, 0 for +z and a quarter turn for +x
 * @param half   half its width on the ground, in blocks
 * @param high   its height in the middle
 * @param since  when it began to open
 */
public record DomeGap(BlockPos source, float turn, float half, float high, long since) {

	/** Ticks until it is as wide as it gets. */
	public static final int OPENS = 50;

	public static final StreamCodec<ByteBuf, DomeGap> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, DomeGap::source, ByteBufCodecs.FLOAT, DomeGap::turn,
			ByteBufCodecs.FLOAT, DomeGap::half, ByteBufCodecs.FLOAT, DomeGap::high, ByteBufCodecs.VAR_LONG, DomeGap::since, DomeGap::new);
	/** How much of it is there, from 0 to 1. */
	public float open(double now) {
		float x = Math.clamp((float) (now - since) / OPENS, 0f, 1f);
		return x * x * (3 - 2 * x);
	}

	public boolean isIn(Vec3 centre, int ground, Vec3 at, float open) {
		if (open <= 0) return false;
		double x = at.x - centre.x, z = at.z - centre.z, sin = Math.sin(turn), cos = Math.cos(turn);
		if (x * sin + z * cos <= 0) return false;
		double across = (x * cos - z * sin) / (half * open), up = Math.max(0, at.y - ground) / (high * open);
		return across * across + up * up < 1;
	}
}
