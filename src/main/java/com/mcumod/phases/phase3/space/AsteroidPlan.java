package com.mcumod.phases.phase3.space;

import com.mcumod.phases.phase3.nidavellir.NidavellirPlan;
import java.util.ArrayList;
import java.util.List;

/**
 * The asteroids, as a pure function of the coordinates of space: no game class here. A field of them drifts in the middle of
 * the four worlds. Around Nidavellir are the frozen rocks of its own world, in the same places, so that nothing changes when
 * one goes from one world to the other.
 */
public final class AsteroidPlan {

	public enum Mat {
		AIR, ROCK, CRUST, ICE, PALLADIUM, VIBRANIUM, DEEPSLATE, URU
	}

	/** Middle of the field; it is thick up to there, and ends there. */
	public static final int FIELD_X = -1470, FIELD_Z = -1230, THICK = 450, END = 1150;
	public static final int CELL = 96;
	/** Layers of cells, from this one, and how many. */
	private static final int LOWEST_LAYER = -1, LAYERS = 3;
	/** The rocks of Nidavellir further than this from its star are only in its own world. */
	private static final int BOULDERS = 620;
	private static final int DOWN = Planet.OPEN_DOWN;

	/** @param boulder one of those of Nidavellir, in its own coordinates, or null */
	public record Rock(double x, double y, double z, double radius, int seed, boolean ice, boolean palladium, boolean vibranium, NidavellirPlan.Boulder boulder) {

		public Mat at(int bx, int by, int bz) {
			if (boulder != null) {
				return switch (NidavellirPlan.within(boulder, bx - Planet.NIDAVELLIR.x, by + DOWN, bz - Planet.NIDAVELLIR.z)) {
					case ICE -> Mat.ICE;
					case URU -> Mat.URU;
					case ROCK -> Mat.DEEPSLATE;
					default -> Mat.AIR;
				};
			}
			double dx = bx - x, dy = by - y, dz = bz - z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (d > radius) return Mat.AIR;
			double edge = edge(bx, by, bz, dx, dy, dz, d);
			if (d > edge) return Mat.AIR;
			if (vibranium && vein(dx, dy, dz)) return Mat.VIBRANIUM;
			if (palladium && noise(bx / 2.6, by / 2.6, bz / 2.6, seed + 3) > 0.79) return Mat.PALLADIUM;
			if (ice && noise(bx / 7.0, by / 7.0, bz / 7.0, seed + 4) > 0.60 && d > edge - 3) return Mat.ICE;
			return d > edge - 1.6 && noise(bx / 5.0, by / 5.0, bz / 5.0, seed + 5) > 0.42 ? Mat.CRUST : Mat.ROCK;
		}

		/** How far from its middle the ground is, that way: lumps, and two bites out of it. */
		private double edge(double bx, double by, double bz, double dx, double dy, double dz, double d) {
			double lumps = noise(bx / (radius * 0.55), by / (radius * 0.55), bz / (radius * 0.55), seed) * 0.42 + noise(bx / 4.0, by / 4.0, bz / 4.0, seed + 1) * 0.10;
			double edge = radius * (0.54 + lumps);
			for (int i = 0; i < 2; i++) {
				double[] way = way(20 + i);
				double toward = d < 1e-6 ? 0 : (dx * way[0] + dy * way[1] + dz * way[2]) / d;
				edge -= radius * 0.22 * Math.max(0, (toward - 0.80) / 0.20);
			}
			return edge;
		}

		private double[] way(int salt) {
			double turn = hash(seed, salt, 1, 0) * Math.PI * 2, up = hash(seed, salt, 2, 0) * 2 - 1, flat = Math.sqrt(1 - up * up);
			return new double[]{Math.cos(turn) * flat, up, Math.sin(turn) * flat};
		}

		/** A thread of metal from the heart up to the ground, where it shows. */
		private boolean vein(double dx, double dy, double dz) {
			double[] way = way(30);
			double along = Math.max(0, dx * way[0] + dy * way[1] + dz * way[2]);
			double off = Math.sqrt(sq(dx - way[0] * along) + sq(dy - way[1] * along) + sq(dz - way[2] * along));
			return off < (along < 0.5 ? 1.9 : 1.05);
		}

		/** Where the ground is, going out from the middle. */
		public double surface(double wx, double wy, double wz) {
			double far = radius;
			while (far > 1 && at((int) Math.floor(x + wx * far), (int) Math.floor(y + wy * far), (int) Math.floor(z + wz * far)) == Mat.AIR) far -= 0.5;
			return far;
		}
	}

	private AsteroidPlan() {
	}

	/** Those that reach into that square of space. */
	public static List<Rock> rocks(double x0, double z0, double x1, double z1) {
		List<Rock> found = new ArrayList<>();
		if (x1 > FIELD_X - END - CELL && x0 < FIELD_X + END + CELL && z1 > FIELD_Z - END - CELL && z0 < FIELD_Z + END + CELL) {
			for (int cx = cell(x0, CELL); cx <= cell(x1, CELL); cx++) for (int cz = cell(z0, CELL); cz <= cell(z1, CELL); cz++) {
				for (int cy = LOWEST_LAYER; cy < LOWEST_LAYER + LAYERS; cy++) keep(found, asteroid(cx, cy, cz), x0, z0, x1, z1);
			}
		}
		Planet star = Planet.NIDAVELLIR;
		int size = NidavellirPlan.BOULDER_CELL;
		if (x1 > star.x - BOULDERS - size && x0 < star.x + BOULDERS + size && z1 > star.z - BOULDERS - size && z0 < star.z + BOULDERS + size) {
			for (int cx = cell(x0 - star.x, size); cx <= cell(x1 - star.x, size); cx++) for (int cz = cell(z0 - star.z, size); cz <= cell(z1 - star.z, size); cz++) {
				NidavellirPlan.Boulder one = NidavellirPlan.boulder(cx, cz);
				if (one == null || Math.hypot(one.x(), one.z()) > BOULDERS) continue;
				keep(found, new Rock(one.x() + star.x, one.y() - DOWN, one.z() + star.z, one.radius(), cx * 31 + cz, true, false, false, one), x0, z0, x1, z1);
			}
		}
		return found;
	}

	private static int cell(double at, int size) {
		return (int) Math.floor(at / size);
	}

	private static void keep(List<Rock> found, Rock rock, double x0, double z0, double x1, double z1) {
		if (rock != null && rock.x + rock.radius >= x0 && rock.x - rock.radius <= x1 && rock.z + rock.radius >= z0 && rock.z - rock.radius <= z1) found.add(rock);
	}

	/** One stays within its cell. */
	private static Rock asteroid(int cx, int cy, int cz) {
		double far = Math.hypot((cx + 0.5) * CELL - FIELD_X, (cz + 0.5) * CELL - FIELD_Z);
		double chance = 0.42 * Math.clamp((END - far) / (END - THICK), 0, 1);
		if (hash(cx, cy, cz, 40) >= chance) return null;
		double radius = 8 + 22 * Math.pow(hash(cx, cy, cz, 41), 2.2), room = CELL / 2.0 - radius - 2;
		double x = (cx + 0.5) * CELL + (hash(cx, cy, cz, 42) * 2 - 1) * room, y = (cy + 0.5) * CELL + (hash(cx, cy, cz, 43) * 2 - 1) * room;
		double z = (cz + 0.5) * CELL + (hash(cx, cy, cz, 44) * 2 - 1) * room, metal = hash(cx, cy, cz, 45);
		boolean vibranium = metal < 0.16;
		return new Rock(x, y, z, radius, cx * 7919 + cy * 104729 + cz * 31, hash(cx, cy, cz, 46) < 0.45, metal < 0.62 && !vibranium, vibranium, null);
	}

	/** Blocks of free way before somebody who goes that way, up to {@code reach}; a ship is as wide as {@code wide}. */
	public static double clear(double x, double y, double z, ShipFlight.Motion way, double wide, double reach) {
		double speed = way.length();
		if (speed < 1e-6) return reach;
		double vx = way.x() / speed, vy = way.y() / speed, vz = way.z() / speed, clear = reach;
		for (Rock rock : rocks(x - reach, z - reach, x + reach, z + reach)) {
			double dx = rock.x - x, dy = rock.y - y, dz = rock.z - z, along = dx * vx + dy * vy + dz * vz;
			double off = Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - along * along));
			if (along > 0 && off < rock.radius + wide) clear = Math.min(clear, Math.max(0, along - rock.radius - wide));
		}
		return clear;
	}

	private static double sq(double v) {
		return v * v;
	}

	/** 0 to 1, always the same for the same place. */
	public static double hash(int x, int y, int z, int salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ y * 0xD6E8FEB86659FD93L ^ salt * 0x165667B19E3779F9L;
		h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 32) & 0xFFFFFF) / (double) 0x1000000;
	}

	/** Smooth, 0 to 1. */
	public static double noise(double x, double y, double z, int salt) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
		double fx = smooth(x - ix), fy = smooth(y - iy), fz = smooth(z - iz), sum = 0;
		for (int i = 0; i < 8; i++) {
			double share = ((i & 1) == 0 ? 1 - fx : fx) * ((i & 2) == 0 ? 1 - fy : fy) * ((i & 4) == 0 ? 1 - fz : fz);
			if (share > 0) sum += share * hash(ix + (i & 1), iy + (i >> 1 & 1), iz + (i >> 2), salt);
		}
		return sum;
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}
}
