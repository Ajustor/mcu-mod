package com.mcumod.phases.dormammu.dark;

/**
 * What floats where in the Dark Dimension, as a pure function of the coordinates: no game class here, like {@code VormirPlan}.
 * <p>
 * One islet with a flat top, where one arrives; all around it, others that lead nowhere, great spheres, and the filaments that
 * hold them together. The north is left empty: that is where he looks from.
 */
public final class DarkPlan {

	public enum Mat {
		AIR, STONE, CRUST, FILAMENT, ORB, EMBER
	}

	/** Feet of whoever stands on the islet. */
	public static final int FLOOR = 100;
	/** Of its flat top; the rim goes a little further. */
	public static final int RADIUS = 18;
	/** Where one comes in, and where one leaves again: a spur on the south side. */
	public static final int ARRIVAL_Z = 10, EXIT_Z = 27;
	/** The middle of his face, and half its height. */
	public static final int FACE_Y = FLOOR + 20, FACE_Z = -64, FACE_HIGH = 36;
	/** Lower than that there is only the fall. */
	public static final int LOST = FLOOR - 26;
	/** Of what is built. */
	public static final int LOWEST = 30, HIGHEST = 200;
	private static final int CELL = 46;

	private DarkPlan() {
	}

	/** Something that floats. @param kind 0 an islet, 1 and 2 a sphere */
	private record Body(double x, double y, double z, double size, int kind) {
	}

	/** One column, worked out once. */
	public static final class Column {
		private final int x, z;
		private final Body[] near = new Body[9];
		/** Lowest and highest block of each filament that crosses it. */
		private final int[] low = new int[18], high = new int[18];
		private int threads;

		private Column(int x, int z) {
			this.x = x;
			this.z = z;
			int cx = Math.floorDiv(x, CELL), cz = Math.floorDiv(z, CELL), n = 0;
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
				Body one = body(cx + i, cz + j);
				near[n++] = one;
				if (one == null) continue;
				thread(one, body(cx + i + 1, cz + j));
				thread(one, body(cx + i, cz + j + 1));
			}
		}

		/** Hangs between the two, lower in the middle. */
		private void thread(Body a, Body b) {
			if (b == null) return;
			double dx = b.x - a.x, dz = b.z - a.z, length = dx * dx + dz * dz;
			double t = ((x + 0.5 - a.x) * dx + (z + 0.5 - a.z) * dz) / length;
			if (t < 0 || t > 1 || Math.hypot(a.x + dx * t - x - 0.5, a.z + dz * t - z - 0.5) > 0.75) return;
			double step = 0.6 / Math.sqrt(length), one = hang(a, b, t - step), two = hang(a, b, t + step);
			low[threads] = (int) Math.floor(Math.min(one, two));
			high[threads++] = (int) Math.floor(Math.max(one, two));
		}

		private static double hang(Body a, Body b, double t) {
			return a.y + (b.y - a.y) * t - 14 * 4 * t * (1 - t);
		}

		public Mat at(int y) {
			if (y < LOWEST || y > HIGHEST) return Mat.AIR;
			Mat home = home(x, y, z);
			if (home != null) return home;
			for (Body one : near) {
				if (one == null) continue;
				Mat mat = one.kind == 0 ? islet(one, x, y, z) : sphere(one, x, y, z);
				if (mat != null) return mat;
			}
			for (int i = 0; i < threads; i++) if (y >= low[i] && y <= high[i]) return Mat.FILAMENT;
			return Mat.AIR;
		}
	}

	public static Column column(int x, int z) {
		return new Column(x, z);
	}

	/** Nothing else than the islet itself comes near it, nor between it and him. */
	static boolean isClear(double x, double z, double size) {
		return Math.hypot(x, z) > 58 + size && !(Math.abs(x) < 74 + size && z < 0 && z > -170);
	}

	private static Body body(int cx, int cz) {
		double size = 4 + 8 * hash(cx, cz, 1);
		int kind = hash(cx, cz, 2) < 0.55 ? 0 : hash(cx, cz, 3) < 0.5 ? 1 : 2;
		if (kind > 0) size *= 0.8;
		double x = (cx + 0.3 + 0.4 * hash(cx, cz, 4)) * CELL, z = (cz + 0.3 + 0.4 * hash(cx, cz, 5)) * CELL;
		if (!isClear(x, z, size)) return null;
		return new Body(x, 62 + 118 * hash(cx, cz, 6), z, size, kind);
	}

	/** The one islet that matters. Null where it is not. */
	private static Mat home(int x, int y, int z) {
		double far = Math.hypot(x, z);
		// The spur, and what stands at its end.
		boolean spur = Math.abs(x) <= 2 && z > 0 && z <= EXIT_Z + 2;
		if (far > 27 && !spur) return null;
		int up = y - FLOOR;
		double edge = RADIUS + 2.6 + 2.4 * noise(x / 5.0, z / 5.0, 21);
		if (spur && far >= edge) {
			if (up >= 0 || up < -3 - noise(x / 2.0, z / 2.0, 22) * 2) return null;
			return up == -1 ? Math.abs(x) == 2 ? Mat.CRUST : Mat.STONE : Mat.STONE;
		}
		if (up >= 0) {
			// Horns of rock, bent over the edge: never on the flat part, nor in the way out, nor before him.
			int horn = (int) Math.floor((Math.atan2(z, x) + Math.PI) / (Math.PI * 2) * 14);
			double middle = (horn + 0.5) / 14 * Math.PI * 2 - Math.PI, tall = 4 + 7 * hash(horn, 3, 23);
			if (spur || Math.abs(x) <= 4 && z > 0 || Math.sin(middle) < -0.75 || up > tall) return null;
			double lean = RADIUS + 2.6 + up * up * 0.035, width = 1.5 * (1 - up / tall) + 0.35;
			return Math.hypot(x - Math.cos(middle) * lean, z - Math.sin(middle) * lean) < width ? up > tall - 2 ? Mat.EMBER : Mat.STONE : null;
		}
		// Flat above, a root below.
		double root = -3 - 26 * Math.pow(Math.max(0, 1 - far / edge), 0.75) - 5 * noise(x / 3.0, z / 3.0, 24);
		if (far > edge || up < root) return null;
		if (up == -1) return floor(x, z, far);
		return up < root + 2 && hash(x, z, 25) < 0.12 ? Mat.EMBER : Mat.STONE;
	}

	/** Two rings and the veins that join them: one can tell where one is. */
	private static Mat floor(int x, int z, double far) {
		if (Math.abs(far - 3.5) < 0.5) return Mat.FILAMENT;
		if (Math.abs(far - (RADIUS - 0.5)) < 0.5) return Mat.CRUST;
		double vein = Math.abs(noise(x / 7.0, z / 7.0, 26) - 0.5);
		return vein < 0.035 ? Mat.CRUST : Mat.STONE;
	}

	private static Mat islet(Body one, int x, int y, int z) {
		double far = Math.hypot(x + 0.5 - one.x, z + 0.5 - one.z), up = y - one.y;
		double edge = one.size * (0.8 + 0.4 * noise(x / 4.0, z / 4.0, 31));
		if (far > edge) return null;
		double top = 1.6 * noise(x / 5.0, z / 5.0, 32), root = -one.size * 1.7 * Math.pow(1 - far / edge, 0.7) - 1;
		if (up > top || up < root) return null;
		return up > top - 1 ? Mat.CRUST : up < root + 1.5 && hash(x, z, 33) < 0.2 ? Mat.EMBER : Mat.STONE;
	}

	/** Hollow: nobody will ever look inside. */
	private static Mat sphere(Body one, int x, int y, int z) {
		double far = Math.sqrt((x + 0.5 - one.x) * (x + 0.5 - one.x) + (y + 0.5 - one.y) * (y + 0.5 - one.y) + (z + 0.5 - one.z) * (z + 0.5 - one.z));
		if (far > one.size || far < one.size - 1.8) return null;
		double band = noise(x / 6.0, y / 2.5 + z / 6.0, 41);
		return band > 0.62 ? Mat.STONE : one.kind == 1 ? Mat.ORB : Mat.EMBER;
	}

	// ------------------------------------------------------------------------------------------------ chance, always the same

	static double hash(int x, int z, int salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
		h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
		return (h >>> 40) / (double) (1 << 24);
	}

	static double noise(double x, double z, int salt) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = hash(ix, iz, salt) * (1 - fx) + hash(ix + 1, iz, salt) * fx, b = hash(ix, iz + 1, salt) * (1 - fx) + hash(ix + 1, iz + 1, salt) * fx;
		return a * (1 - fz) + b * fz;
	}
}
