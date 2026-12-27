package com.mcumod.phases.hela;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * What everybody sees of Ragnarok: the sky of Asgard. Both sides work out the rest from here.
 *
 * @param since game time at which the phase began
 */
public record Embers(Phase phase, long since) {

	public enum Phase {
		/** Green embers rise, more and more of them. */
		RISING,
		/** The sky is green, the dead march. */
		GREEN,
		/** The bridge held: it turns red. */
		RED,
		/** It clears. */
		FADING,
		/** It clears without ever having been red. */
		LIFTING
	}

	public static final StreamCodec<ByteBuf, Embers> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> Phase.values()[Math.clamp(i, 0, Phase.values().length - 1)], Phase::ordinal), Embers::phase,
			ByteBufCodecs.VAR_LONG, Embers::since,
			Embers::new);

	/** How much of the sky it has taken, from 0 to 1. */
	public float strength(double now) {
		float t = (float) (now - since);
		return switch (phase) {
			case RISING -> smooth(t / RagnarokRules.Stage.NOTICE.lasts());
			case GREEN, RED -> 1f;
			case FADING, LIFTING -> 1f - smooth(t / RagnarokRules.Stage.SETTLING.lasts());
		};
	}

	/** From green, 0, to red, 1. */
	public float red(double now) {
		return switch (phase) {
			case RISING, GREEN, LIFTING -> 0f;
			case RED -> smooth((float) (now - since) / 160f);
			case FADING -> 1f;
		};
	}

	private static float smooth(float x) {
		float c = Mth.clamp(x, 0f, 1f);
		return c * c * (3 - 2 * c);
	}
}
