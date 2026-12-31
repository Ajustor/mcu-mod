package com.mcumod.core.energy;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * A shield of energy somebody carries, as everybody sees it. Synced, never saved.
 *
 * @param since  game time it was raised or lowered
 */
public record EnergyShield(Kind kind, EnergyReserve reserve, boolean raised, long since) {

	/** Ticks to unfold, and to fold back. */
	public static final int UNFOLDS = 6;

	/**
	 * What a shield is, whoever carries it.
	 *
	 * @param halfAngle of what it covers in front of whoever carries it, in degrees; 180 is all around
	 * @param size      half of its height, in blocks
	 * @param behind    whether it covers their back instead
	 */
	public record Kind(float halfAngle, float size, int colour, EnergyReserve.Rules rules, boolean behind) {

		public static final StreamCodec<ByteBuf, Kind> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Kind::halfAngle, ByteBufCodecs.FLOAT, Kind::size,
				ByteBufCodecs.INT, Kind::colour, EnergyReserve.Rules.STREAM_CODEC, Kind::rules, ByteBufCodecs.BOOL, Kind::behind, Kind::new);

		/** Held in front. */
		public static Kind front(float halfAngle, float size, int colour, EnergyReserve.Rules rules) {
			return new Kind(halfAngle, size, colour, rules, false);
		}

		/** At one's back. */
		public static Kind back(float halfAngle, float size, int colour, EnergyReserve.Rules rules) {
			return new Kind(halfAngle, size, colour, rules, true);
		}

		/** A bubble. */
		public static Kind around(float size, int colour, EnergyReserve.Rules rules) {
			return new Kind(180, size, colour, rules, false);
		}

		public boolean isAround() {
			return halfAngle >= 180;
		}

		/** @param facing where the body is turned; heights do not count: a shield is as tall as whoever carries it */
		public boolean covers(Vec3 facing, Vec3 towardsBlow) {
			if (isAround()) return true;
			Vec3 a = new Vec3(facing.x, 0, facing.z), b = new Vec3(towardsBlow.x, 0, towardsBlow.z);
			if (b.lengthSqr() < 1.0e-6 || a.lengthSqr() < 1.0e-6) return true;
			return a.normalize().dot(b.normalize()) * (behind ? -1 : 1) >= Math.cos(Math.toRadians(halfAngle));
		}
	}

	public static final StreamCodec<ByteBuf, EnergyShield> STREAM_CODEC = StreamCodec.composite(Kind.STREAM_CODEC, EnergyShield::kind,
			EnergyReserve.STREAM_CODEC, EnergyShield::reserve, ByteBufCodecs.BOOL, EnergyShield::raised, ByteBufCodecs.VAR_LONG, EnergyShield::since, EnergyShield::new);

	/** Whether it stops a blow right now. */
	public boolean up(long now) {
		return raised && reserve.holds(kind.rules(), now);
	}

	/** How unfolded it is, 0 to 1. */
	public float open(double now) {
		boolean up = up((long) now);
		long turned = reserve.turned(kind.rules(), (long) now);
		float t = (float) Math.clamp((now - Math.max(since, raised ? turned : -1)) / UNFOLDS, 0, 1);
		return up ? t : raised || reserve.holds(kind.rules(), (long) now) ? 1 - t : 0;
	}
}
