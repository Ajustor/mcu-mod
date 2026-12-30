package com.mcumod.core.world;

import java.util.List;
import net.minecraft.util.Mth;

/**
 * Chance that depends on the place only: asked twice for the same block, it answers the same, whichever chunk is drawn first. What
 * wears a wall, scatters stones or bends a path.
 */
public record Grain(long seed) {

	/** Another one, for something else in the same place. */
	public Grain of(int salt) {
		return new Grain(mix(seed + salt * 0x9E3779B97F4A7C15L));
	}

	/** From 0 to 1, 1 excluded. */
	public double at(int x, int y, int z) {
		return (mix(seed ^ x * 0x4F9939F508L ^ y * 0x9E3779B97F4AL ^ z * 0x1EF1565BD5L) >>> 11) * 0x1.0p-53;
	}

	public double at(int x, int z) {
		return at(x, 0, z);
	}

	/** From {@code low} to {@code high}, both included. */
	public int between(int low, int high, int which) {
		return low + (int) (at(which, 7, 0) * (high - low + 1));
	}

	public <T> T pick(List<T> among, int x, int y, int z) {
		return among.get((int) (at(x, y, z) * among.size()));
	}

	/** The same without jumps, from 0 to 1: patches of about that many blocks. */
	public double patch(double x, double z, double size) {
		double u = x / size, v = z / size;
		int x0 = Mth.floor(u), z0 = Mth.floor(v);
		double s = smooth(u - x0), t = smooth(v - z0);
		return Mth.lerp2(s, t, at(x0, z0), at(x0 + 1, z0), at(x0, z0 + 1), at(x0 + 1, z0 + 1));
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	private static long mix(long z) {
		z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
		z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
		return z ^ z >>> 31;
	}
}
