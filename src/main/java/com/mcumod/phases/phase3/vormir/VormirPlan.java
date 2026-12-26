package com.mcumod.phases.phase3.vormir;

/**
 * What stands where on Vormir, as a pure function of the coordinates: no game class here, like {@code NidavellirPlan}.
 * <p>
 * Dunes and shallow water under a dying light, needles of rock, and one mountain. A path climbs it from the south; at the top,
 * between two towers, the edge from which one throws what one loves. North of it there is only the fall.
 */
public final class VormirPlan {

	public enum Mat {
		AIR, BEDROCK, ROCK, SAND, WATER, SLAB, STEP, CARVED, ALTAR
	}

	/** Where one stands at the foot of the path, and at the top. */
	public static final int FOOT = 65, SUMMIT = 118;
	/** Both ends of the path. */
	public static final int PATH_LOW = 122, PATH_HIGH = 14;
	/** The altar, and the edge right behind it. */
	public static final int ALTAR_Z = -9, EDGE_Z = -12;
	/** The stone circle below the edge. */
	public static final int CIRCLE_Z = -27;
	/** The shallow water where one wakes up. */
	public static final int POOL_X = 17, POOL_Z = 137;
	/** Water up to there, not included. */
	public static final int WATER = 63;
	public static final int LOWEST = 16, HIGHEST = 160;
	public static final int ARRIVAL_Z = 130;
	private static final int CELL = 64;

	private VormirPlan() {
	}

	/** One column, worked out once. */
	public static final class Column {
		private final int x, z;
		private final double height;

		private Column(int x, int z) {
			this.x = x;
			this.z = z;
			this.height = height(x, z);
		}

		/** Nothing above it. */
		public int top() {
			if (Math.abs(x) < 16 && z > EDGE_Z - 6 && z < 20) return HIGHEST;
			int path = Math.abs(x) <= 3 && z < PATH_LOW && z > PATH_HIGH - 1 ? FOOT + halves(z) / 2 : WATER;
			return Math.min(HIGHEST, Math.max((int) Math.ceil(height), path));
		}

		public Mat at(int y) {
			if (y <= LOWEST) return Mat.BEDROCK;
			Mat built = built(x, y, z);
			if (built != null) return built;
			if (y < height) return y > height - 4 && height < 82 ? Mat.SAND : Mat.ROCK;
			return y < WATER ? Mat.WATER : Mat.AIR;
		}
	}

	public static Column column(int x, int z) {
		return new Column(x, z);
	}

	/** Half blocks above the foot of the path, for somebody that far up. */
	static int halves(int z) {
		if (z >= PATH_LOW) return 0;
		return Math.min((SUMMIT - FOOT) * 2, (int) Math.floor((PATH_LOW - z) * 2.0 * (SUMMIT - FOOT) / (PATH_LOW - PATH_HIGH)));
	}

	private static Mat built(int x, int y, int z) {
		int side = Math.abs(x);
		// The path: a slab every other step, so that nobody has to jump.
		if (side <= 3 && z < PATH_LOW && z > PATH_HIGH - 1) {
			int halves = halves(z), floor = FOOT + halves / 2;
			if (y == floor && halves % 2 == 1) return Mat.SLAB;
			if (y == floor - 1) return Mat.STEP;
			if (y >= floor && y < floor + 24) return Mat.AIR;
		}
		// The summit.
		if (z <= PATH_HIGH && z >= EDGE_Z && side <= 13) {
			if (side >= 7 && side <= 12 && z >= -10 && z <= -4) return tower(side, y, z);
			if (y == SUMMIT - 1) return side <= 4 && (side == 4 || Math.floorMod(z, 6) == 0) || side <= 6 && z <= -4 ? Mat.CARVED : Mat.ROCK;
			if (side == 0 && z == ALTAR_Z && y == SUMMIT) return Mat.ALTAR;
			// The lintel between the towers.
			if (side < 7 && z >= -8 && z <= -6 && y >= SUMMIT + 21 && y <= SUMMIT + 23) return Mat.CARVED;
			if (y >= SUMMIT) return Mat.AIR;
		}
		// Where it ends.
		double r = Math.hypot(x, z - CIRCLE_Z);
		if (r < 11 && y >= WATER - 1) {
			if (y == WATER) return r < 8.5 ? Math.abs(r - 6) < 0.6 || r < 1.5 ? Mat.CARVED : Mat.STEP : Mat.SAND;
			return y < WATER ? Mat.ROCK : Mat.AIR;
		}
		return null;
	}

	/** Two blocks of dark stone reaching for the sky, slit from top to bottom. */
	private static Mat tower(int side, int y, int z) {
		int up = y - SUMMIT;
		if (up < 0) return Mat.ROCK;
		int tall = 36 - Math.abs(side - 9) * 3 - Math.abs(z + 7);
		int in = up / 14;
		if (up > tall || side < 7 + in / 2 || side > 12 - in || z < -10 + in || z > -4 - in) return Mat.AIR;
		if (z == -7 && up > 3 && up % 9 != 0) return Mat.AIR;
		return up % 9 == 0 || side == 7 + in / 2 ? Mat.CARVED : Mat.ROCK;
	}

	private static double height(int x, int z) {
		double land = 58 + 11 * noise(x / 46.0 + 0.6 * noise(z / 30.0, x / 60.0, 3), z / 27.0, 1) + 2.2 * noise(x / 9.0, z / 7.0, 2);
		land = Math.max(land, needle(x, z));
		land = blend(land, WATER + 1, Math.hypot(x, z - CIRCLE_Z), 9, 26);
		double mountain = mountain(x, z);
		double h = Math.max(land, mountain);
		int side = Math.abs(x);
		if (z < PATH_LOW + 4 && z >= PATH_HIGH && side > 3 && side < 24) {
			double path = FOOT + halves(z) / 2.0;
			h = Math.max(path - (side - 3) * 1.3, Math.min(h, path - 1 + (side - 3) * 2.2 + 3 * noise(x / 3.0, z / 3.0, 9)));
		}
		// Last of all: nothing may cover the place where one arrives, nor the water.
		h = blend(h, FOOT, Math.hypot(x, z - ARRIVAL_Z), 9, 20);
		return blend(h, WATER - 1.6, Math.hypot(x - POOL_X, z - POOL_Z), 5, 9);
	}

	private static double mountain(int x, int z) {
		double along = z > 0 ? Math.max(0, z - 12) * 0.92 : 0;
		double d = Math.max(0, Math.hypot(x, along) - 13);
		if (d > 112) return 0;
		double ridges = 1 - Math.abs(2 * noise(x / 21.0, z / 21.0, 4) - 1);
		double h = 58 + (SUMMIT - 58) * Math.pow(1 - d / 112, 1.25) + Math.min(1, d / 14) * Math.min(1, (112 - d) / 40) * (22 * ridges - 9 + 7 * noise(x / 6.0, z / 6.0, 5));
		double edge = EDGE_Z - (Math.abs(x) < 7 ? 0 : 9 * noise(x / 8.0, 0.5, 6));
		if (z >= edge) return h;
		// Nothing but a wall, and what fell from it.
		return h - (edge - z) * 26;
	}

	private static double needle(int x, int z) {
		int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL);
		if (hash(cx, cz, 20) < 0.45) return 0;
		double mx = (cx + 0.25 + 0.5 * hash(cx, cz, 21)) * CELL, mz = (cz + 0.25 + 0.5 * hash(cx, cz, 22)) * CELL;
		if (Math.hypot(mx, mz) < 128 || Math.hypot(mx, mz - ARRIVAL_Z) < 40) return 0;
		double radius = 4 + 7 * hash(cx, cz, 23), d = Math.hypot(x - mx, z - mz) + 2.5 * noise(x / 3.0, z / 3.0, 24);
		return d > radius ? 0 : 62 + (18 + 40 * hash(cx, cz, 25)) * Math.pow(1 - d / radius, 0.55);
	}

	/** {@code to} within {@code near}, {@code from} beyond {@code far}. */
	public static double blend(double from, double to, double d, double near, double far) {
		if (d >= far) return from;
		double t = d <= near ? 0 : (d - near) / (far - near);
		t = t * t * (3 - 2 * t);
		return to + (from - to) * t;
	}

	/** 0 to 1, always the same for the same place. */
	public static double hash(int x, int z, int salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
		h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 32) & 0xFFFFFF) / (double) 0x1000000;
	}

	/** Smooth, 0 to 1. */
	public static double noise(double x, double z, int salt) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = hash(ix, iz, salt), b = hash(ix + 1, iz, salt), c = hash(ix, iz + 1, salt), d = hash(ix + 1, iz + 1, salt);
		return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
	}
}
