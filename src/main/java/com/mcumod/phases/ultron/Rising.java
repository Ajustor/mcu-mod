package com.mcumod.phases.ultron;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * What everybody sees of a town that leaves the ground, on its level: nothing of it moves, the dust, the stones in the air and
 * the horizon say it does. Both sides work out the rest from here.
 *
 * @param block whether the core is a block of its own; one that is not has to be drawn
 * @param since game time at which the phase began
 */
public record Rising(BlockPos core, Phase phase, long since, boolean block) {

	public enum Phase {
		/** The core lights up. */
		WAKING,
		/** The ground shakes. */
		SHAKING,
		ALOFT,
		SETTLING
	}

	public static final StreamCodec<ByteBuf, Rising> STREAM_CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Rising::core,
			ByteBufCodecs.idMapper(i -> Phase.values()[Math.clamp(i, 0, Phase.values().length - 1)], Phase::ordinal), Rising::phase,
			ByteBufCodecs.VAR_LONG, Rising::since,
			ByteBufCodecs.BOOL, Rising::block,
			Rising::new);
	/** How far from the core it is felt. */
	public static final double EDGE = 46;

	public Vec3 heart() {
		return Vec3.atCenterOf(core);
	}

	/** How much of it has left the ground, from 0 to 1. */
	public float lift(double now) {
		float t = (float) (now - since);
		return switch (phase) {
			case WAKING -> 0f;
			case SHAKING -> smooth(t / UprisingRules.Stage.QUAKE.lasts());
			case ALOFT -> 1f;
			case SETTLING -> 1f - smooth(t / UprisingRules.Stage.SETTLING.lasts());
		};
	}

	/** How much the ground shakes, from 0 to 1: a lot at first and at the end, now and then in between. */
	public float tremor(double now) {
		float t = (float) (now - since);
		return switch (phase) {
			case WAKING -> 0.12f * Mth.clamp(t / 100f, 0f, 1f);
			case SHAKING -> Mth.clamp(t / 14f, 0f, 1f) * (1f - 0.55f * Mth.clamp(t / UprisingRules.Stage.QUAKE.lasts(), 0f, 1f));
			case ALOFT -> 0.45f * Math.max(0f, 1f - t / 40f) + 0.35f * Math.max(0f, Mth.sin(t * 0.011f) - 0.86f) / 0.14f;
			case SETTLING -> 0.8f * Mth.sin(Mth.clamp(t / UprisingRules.Stage.SETTLING.lasts(), 0f, 1f) * Mth.PI);
		};
	}

	private static float smooth(float x) {
		float c = Mth.clamp(x, 0f, 1f);
		return c * c * (3 - 2 * c);
	}
}
