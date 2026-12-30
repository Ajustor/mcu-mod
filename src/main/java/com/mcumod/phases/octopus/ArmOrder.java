package com.mcumod.phases.octopus;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * What one arm is told, as everybody gets it.
 *
 * @param at     where to, for a mode that {@link ArmMode#aims}
 * @param normal out of the surface, for a claw that is planted
 * @param entity what it follows, by its number, or -1: {@code at} is then where that was
 * @param since  game time at which it was told: the same order again is another one
 */
public record ArmOrder(ArmMode mode, Vec3 at, Vec3 normal, int entity, long since) {

	public static final int NOBODY = -1;

	public static final StreamCodec<ByteBuf, ArmOrder> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> ArmMode.values()[Math.clamp(i, 0, ArmMode.values().length - 1)], ArmMode::ordinal), ArmOrder::mode,
			Vec3.STREAM_CODEC, ArmOrder::at, Vec3.STREAM_CODEC, ArmOrder::normal,
			ByteBufCodecs.VAR_INT, ArmOrder::entity, ByteBufCodecs.VAR_LONG, ArmOrder::since,
			ArmOrder::new);

	/** All they do is hold themselves that way. */
	static ArmOrder of(ArmMode mode) {
		return new ArmOrder(mode, Vec3.ZERO, Vec3.ZERO, NOBODY, 0);
	}
}
