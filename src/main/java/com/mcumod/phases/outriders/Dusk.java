package com.mcumod.phases.outriders;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * What everybody sees of an assault: the day that goes out over a place. Both sides work out the rest from here.
 *
 * @param at    the middle of the darkness
 * @param lifts whether it goes away, instead of coming
 * @param since game time at which that began
 */
public record Dusk(BlockPos at, boolean lifts, long since) {

	private static final int COMES = 220, GOES = OutriderRules.Stage.SETTLING.lasts();
	/** Whole up to there, gone from there. */
	private static final double WHOLE = 190, GONE = 300;

	public static final StreamCodec<ByteBuf, Dusk> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Dusk::at, ByteBufCodecs.BOOL, Dusk::lifts, ByteBufCodecs.VAR_LONG, Dusk::since, Dusk::new);

	/** How dark it is for somebody there, from 0 to 1. */
	public float strength(double now, double x, double z) {
		float t = (float) (now - since), time = lifts ? 1 - smooth(t / GOES) : smooth(t / COMES);
		return time * smooth((float) ((GONE - Math.hypot(x - at.getX(), z - at.getZ())) / (GONE - WHOLE)));
	}

	private static float smooth(float x) {
		float c = Mth.clamp(x, 0f, 1f);
		return c * c * (3 - 2 * c);
	}
}
