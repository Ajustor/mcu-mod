package com.mcumod.phases.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * The hole in the sky as everybody sees it: where it is, what it is doing and since when. Sent only when that changes; both sides
 * then find its size from the time alone.
 *
 * @param device the machine right below it
 * @param plane  height of the hole itself
 * @param since  game time
 * @param from   how wide it was then, 0 to 1
 */
public record SkyHole(BlockPos device, int plane, Phase phase, long since, float from) {

	/** Never saved, only sent. */
	public enum Phase {
		/** The machine wakes up: sparks, and a thread of light. */
		CHARGING,
		/** The beam climbs. */
		RISING,
		OPENING, OPEN, CLOSING
	}

	/** Half of its width once open, in blocks. */
	public static final double RADIUS = 34;
	/** Above the machine. */
	public static final int HEIGHT = 90;
	public static final int CHARGES = 160, RISES = 50, OPENS = 140, CLOSES = 90;
	/** The game's own clouds, and how far the hole keeps from them: they would cut it in two. */
	private static final int CLOUDS = 194, CLEAR = 26;

	public static final StreamCodec<RegistryFriendlyByteBuf, SkyHole> STREAM_CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SkyHole::device,
			ByteBufCodecs.VAR_INT, SkyHole::plane,
			ByteBufCodecs.VAR_INT.map(i -> Phase.values()[Math.floorMod(i, Phase.values().length)], Phase::ordinal), SkyHole::phase,
			ByteBufCodecs.VAR_LONG, SkyHole::since,
			ByteBufCodecs.FLOAT, SkyHole::from,
			SkyHole::new);

	/** How high the hole opens above a machine that stands there. */
	public static int planeAbove(int device) {
		int plane = device + HEIGHT;
		return Math.abs(plane - CLOUDS) >= CLEAR ? plane : plane >= CLOUDS || CLOUDS - CLEAR - device < HEIGHT - CLEAR ? CLOUDS + CLEAR : CLOUDS - CLEAR;
	}

	public Vec3 centre() {
		return new Vec3(device.getX() + 0.5, plane, device.getZ() + 0.5);
	}

	/** How wide it is, 0 to 1. */
	public float width(double now) {
		float t = (float) Math.max(0, now - since);
		return switch (phase) {
			case CHARGING, RISING -> 0f;
			// It tears a little, holds, then gives way.
			case OPENING -> {
				float p = Math.min(1f, t / OPENS);
				yield 0.12f * ease(Math.min(1f, p * 4)) + 0.88f * ease(Math.clamp((p - 0.3f) / 0.7f, 0f, 1f));
			}
			case OPEN -> 1f;
			case CLOSING -> from * (1 - (float) Math.pow(Math.min(1f, t / (CLOSES - 14)), 2.2));
		};
	}

	/** How far up the beam is, 0 to 1. It is cut from below: see {@link #cut}. */
	public float beam(double now) {
		float t = (float) Math.max(0, now - since);
		return switch (phase) {
			case CHARGING -> 0f;
			case RISING -> Math.min(1f, t / (RISES - 12));
			default -> 1f;
		};
	}

	/** Part of the beam already gone, from the machine up, 0 to 1. */
	public float cut(double now) {
		return phase == Phase.CLOSING ? (float) Math.clamp((now - since - 6) / 26, 0, 1) : 0f;
	}

	/** Of the storm around it: it gathers before the hole opens, and stays a moment after. */
	public float storm(double now) {
		float t = (float) Math.max(0, now - since);
		return switch (phase) {
			case CHARGING -> 0.25f * Math.min(1f, t / CHARGES);
			case RISING -> 0.25f + 0.35f * Math.min(1f, t / RISES);
			case OPENING -> 0.6f + 0.4f * Math.min(1f, t / OPENS * 1.5f);
			case OPEN -> 1f;
			case CLOSING -> Math.max(0f, 1 - t / CLOSES);
		};
	}

	/** Under it or over it, and not beside. */
	public boolean spans(Vec3 at) {
		Vec3 centre = centre();
		return Math.hypot(at.x - centre.x, at.z - centre.z) < RADIUS;
	}

	private static float ease(float x) {
		return x * x * (3 - 2 * x);
	}
}
