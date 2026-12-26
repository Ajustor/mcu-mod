package com.mcumod.phases.phase3.titan;

import static com.mcumod.phases.phase3.vormir.VormirPlan.blend;
import static com.mcumod.phases.phase3.vormir.VormirPlan.hash;
import static com.mcumod.phases.phase3.vormir.VormirPlan.noise;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands where on Titan, as a pure function of the coordinates: no game class here, like {@code VormirPlan}.
 * <p>
 * Rust-coloured dunes, a dead city of pale towers, the great mills that once fed it, and pieces of a moon that never finished
 * falling. The ship comes down south of a sundial as wide as a square; a ring-shaped wreck lies to the west.
 */
public final class TitanPlan {

	public enum Mat {
		AIR, BEDROCK, ROCK, SAND, SANDSTONE, BAND, BAND_DARK, RUBBLE,
		WALL, WALL_WORN, TRIM, FLOOR, PAVING, INLAY, DARK_INLAY,
		IRON, IRON_WORN, PADDLE, AXLE,
		MOON, MOON_DARK,
		HULL, HULL_WORN, FRAME, DECK, LAMP
	}

	/** Where one stands on the square and where the ship comes down. */
	public static final int GROUND = 64;
	public static final int LOWEST = 16, HIGHEST = 200;
	public static final int LAND_X = 0, LAND_Z = 64;
	/** The sundial, around 0, 0: flat and empty, wide enough for a fight. */
	public static final int DIAL = 30;
	private static final int PAD = 12;
	/** The old aqueduct, from north to south. */
	private static final int BRIDGE_X = 56, BRIDGE_TOP = 88, SPAN = 18, BRIDGE_NORTH = -320, BRIDGE_SOUTH = 150;
	private static final int BLOCK = 25, MILLS = 360, DEBRIS = 44, CRATERS = 190;

	private TitanPlan() {
	}

	// ------------------------------------------------------------------ mills

	/**
	 * A wheel with paddles, on its axle or fallen.
	 * @param nx   its axle, a unit vector
	 * @param gap  where the rim is broken off, in degrees, and how much of it
	 * @param bare nothing but a piece of the rim
	 */
	record Mill(double x, double y, double z, double radius, double nx, double ny, double nz, double gap, double wide, boolean bare) {

		private static final double HALF = 5;

		static Mill of(double x, double y, double z, double radius, double heading, double lean, double gap, double wide, boolean bare) {
			double a = Math.toRadians(heading), b = Math.toRadians(lean);
			return new Mill(x, y, z, radius, Math.cos(b) * Math.cos(a), Math.sin(b), Math.cos(b) * Math.sin(a), gap, wide, bare);
		}

		double reach() {
			return radius + 8;
		}

		boolean near(int bx, int bz) {
			double dx = bx - x, dz = bz - z, far = reach() + 4;
			if (dx * dx + dz * dz > far * far) return false;
			// Standing upright it is thin.
			double flat = Math.hypot(nx, nz);
			return Math.abs(dx * nx + dz * nz) < (HALF + 8) + reach() * Math.abs(ny) + (1 - flat) * reach();
		}

		Mat at(int bx, int by, int bz) {
			double dx = bx - x, dy = by - y, dz = bz - z, h = dx * nx + dy * ny + dz * nz, side = Math.abs(h);
			Mat stand = stand(dx, dy, dz);
			if (side > HALF + 4) return stand;
			double r = Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - h * h));
			if (r > radius + 7.5) return stand;
			if (!bare && r < 5.5) return r > 4 || side > HALF + 3 ? Mat.IRON : Mat.AXLE;
			if (side > HALF + 0.5) return stand;
			double flat = Math.hypot(nx, nz), ux = flat < 1e-6 ? 1 : -nz / flat, uz = flat < 1e-6 ? 0 : nx / flat;
			double vx = ny * uz, vy = nz * ux - nx * uz, vz = -ny * ux;
			double angle = Math.toDegrees(Math.atan2(dx * vx + dy * vy + dz * vz, dx * ux + dz * uz));
			double from = Math.abs(turn(angle - gap)) - wide / 2 + 5 * noise(r / 3, side / 2 + gap, 71);
			boolean broken = bare ? from > 0 : from < 0;
			boolean flange = side > HALF - 1.2;
			if (!broken) {
				if (Math.abs(r - radius) < 0.9 && holds(bx, by, bz)) return worn(bx, by, bz);
				if (flange && r > radius - 4.5 && r < radius + 1.6) return worn(bx, by, bz);
				double step = 360.0 / Math.round(radius * 0.42), away = Math.abs(turn(angle - Math.round(angle / step) * step)) * r * Math.PI / 180;
				if (r > radius && r < radius + 7 && away < 0.8 && hash((int) Math.round(angle / step), (int) gap, 72) > 0.16) return Mat.PADDLE;
				// Between the two sides, every other rib.
				if (r > radius - 4.5 && r <= radius && away < 0.7) return Mat.IRON;
				if (!bare && flange && Math.abs(r - radius * 0.55) < 1.1) return worn(bx, by, bz);
			}
			if (bare || !flange) return stand;
			double spoke = Math.round(angle / 45) * 45, off = Math.abs(turn(angle - spoke)) * r * Math.PI / 180;
			double until = Math.abs(turn(spoke - gap)) < wide / 2 ? radius * (0.3 + 0.45 * hash((int) spoke, (int) gap, 73)) : radius;
			return off < 1.1 + 1.2 * (1 - r / radius) && r < until ? Mat.IRON : stand;
		}

		/** What carries the axle: two tapering legs. */
		private Mat stand(double dx, double dy, double dz) {
			if (bare || Math.abs(ny) > 0.25 || dy > 4) return Mat.AIR;
			double flat = Math.hypot(nx, nz), along = Math.abs(dx * nx + dz * nz) / flat - HALF - 3.5, aside = Math.abs(dx * nz - dz * nx) / flat;
			double out = 3 + Math.max(0, -dy) * 0.24;
			if (along < -1.6 || along > 1.6 || aside > out) return Mat.AIR;
			boolean edge = aside > out - 2.4 || Math.floorMod((int) dy, 11) < 2 || dy > -5;
			return edge ? Mat.TRIM : Mat.AIR;
		}

		/** The floor of the rim has rusted through here and there. */
		private static boolean holds(int x, int y, int z) {
			return noise((x + y * 0.7) / 3.0, (z - y * 0.6) / 3.0, 74) < 0.72;
		}

		private static Mat worn(int x, int y, int z) {
			return hash(x * 31 + y, z, 75) < 0.25 ? Mat.IRON_WORN : Mat.IRON;
		}
	}

	/** Those one sees from the sundial; the others are far away, wherever chance put them. */
	private static final List<Mill> LANDMARKS = List.of(
			Mill.of(-34, GROUND + 33, -104, 44, 68, 6, 38, 78, false),
			Mill.of(-2, GROUND - 6, -86, 44, 100, 30, 95, 50, true),
			Mill.of(126, GROUND + 15, 22, 36, 205, 57, -60, 70, false));

	private static List<Mill> mills(int x, int z) {
		List<Mill> near = new ArrayList<>(2);
		for (Mill one : LANDMARKS) if (one.near(x, z)) near.add(one);
		int cx = Math.floorDiv(x, MILLS), cz = Math.floorDiv(z, MILLS);
		if (Math.abs(cx * 2 + 1) < 2 && Math.abs(cz * 2 + 1) < 2) return near; // around the sundial
		double radius = 26 + 26 * hash(cx, cz, 61), mx = (cx + 0.3 + 0.4 * hash(cx, cz, 62)) * MILLS, mz = (cz + 0.3 + 0.4 * hash(cx, cz, 63)) * MILLS;
		boolean fallen = hash(cx, cz, 64) < 0.45;
		Mill one = Mill.of(mx, GROUND + (fallen ? 4 : radius * 0.72), mz, radius, 360 * hash(cx, cz, 65), fallen ? 35 + 40 * hash(cx, cz, 66) : 8 * hash(cx, cz, 66),
				360 * hash(cx, cz, 67) - 180, 50 + 80 * hash(cx, cz, 68), false);
		if (one.near(x, z)) near.add(one);
		return near;
	}

	// ------------------------------------------------------------------ city

	/** A tower of a few storeys, broken off slantwise; one in seven lies on its side. */
	private record Tower(double x, double z, double half, double tall, double slope, double way, boolean down, double base, int seed) {

		static Tower in(int cx, int cz) {
			double chance = hash(cx, cz, 30), mx = (cx + 0.32 + 0.36 * hash(cx, cz, 31)) * BLOCK, mz = (cz + 0.32 + 0.36 * hash(cx, cz, 32)) * BLOCK;
			if (chance > city(mx, mz) || !free(mx, mz)) return null;
			double size = hash(cx, cz, 33), half = 5.5 + 4.5 * hash(cx, cz, 34);
			boolean down = hash(cx, cz, 36) < 0.14;
			double tall = down ? 34 : 12 + 62 * size * size;
			return new Tower(mx, mz, down ? 5.5 : half, tall, 0.4 + 1.1 * hash(cx, cz, 35), Math.PI * 2 * hash(cx, cz, 37), down, dunes((int) mx, (int) mz), cx * 7919 + cz);
		}

		/** Where it is in its own terms: across, up, across. Null when out of it. */
		Mat at(int bx, int by, int bz) {
			double dx = bx - x, dz = bz - z, up = by - base + 1.5;
			if (!down) return in(dx, up, dz, bx, by, bz);
			double c = Math.cos(way), s = Math.sin(way);
			return in(dx * c + dz * s, dx * -s + dz * c + tall / 2, up - half * 0.55, bx, by, bz);
		}

		private Mat in(double a, double up, double b, int bx, int by, int bz) {
			if (up < 0 || up > tall + 2) return null;
			double c = Math.cos(way), s = Math.sin(way);
			double top = tall - (down ? 0 : (a * c + b * s + half) * slope) - 5 * noise(a / 3 + seed, b / 3, 38);
			if (up > top) return null;
			int tier = up > tall * 0.72 ? 2 : up > tall * 0.4 ? 1 : 0;
			double wide = half - tier * 1.5, pa = Math.abs(a), pb = Math.abs(b), m = Math.max(Math.max(pa, pb), (pa + pb) * 0.74);
			boolean ledge = up < 2 || Math.abs(up - tall * 0.4) < 1 || Math.abs(up - tall * 0.72) < 1;
			if (m > wide + (ledge ? 1 : 0)) return null;
			// Bites taken out of it.
			for (int i = 0; i < 2; i++) {
				double angle = Math.PI * 2 * hash(seed, i, 39), high = top * (0.25 + 0.6 * hash(seed, i, 40)), size = 3 + 4 * hash(seed, i, 41);
				double ea = a - Math.cos(angle) * wide, eb = b - Math.sin(angle) * wide, eu = (up - high) * 0.7;
				if (ea * ea + eb * eb + eu * eu < size * size) return Mat.AIR;
			}
			double storey = up % 8;
			if (m <= wide - 1.3) return storey < 1 && noise(a / 4 + seed, b / 4 + Math.floor(up / 8), 42) < 0.55 ? Mat.FLOOR : Mat.AIR;
			if (ledge) return Mat.TRIM;
			boolean corner = pa > wide * 0.62 && pb > wide * 0.62;
			if (corner) return Mat.TRIM;
			double along = Math.abs((pa > pb ? b : a));
			// Tall narrow openings, pointed at the top.
			double open = storey < 5.6 ? 1.1 : 0.5;
			if (storey > 2 && storey < 7 && Math.abs(along % 4 - 2) < open) return Mat.AIR;
			return hash(bx * 31 + by, bz, 43) < 0.22 ? Mat.WALL_WORN : Mat.WALL;
		}

		boolean near(int bx, int bz) {
			double far = (down ? Math.hypot(tall / 2, half) : half * 1.4) + 2;
			return Math.hypot(bx - x, bz - z) < far;
		}
	}

	/** How likely a tower is there. */
	private static double city(double x, double z) {
		double heart = 1 - Math.hypot(x - 10, (z + 150) * 0.9) / 170, east = 1 - Math.hypot(x - 110, z - 60) / 90;
		return Math.clamp(Math.max(Math.max(heart * 2.4, east * 1.6), (noise(x / 170, z / 170, 29) - 0.5) * 5), 0, 0.93);
	}

	private static boolean free(double x, double z) {
		if (Math.hypot(x, z) < 62 || Math.hypot(x - LAND_X, z - LAND_Z) < 48 || Math.hypot(x - Wreck.X, z - Wreck.Z) < 62 || furrow(x, z) < 20) return false;
		if (Math.abs(x - BRIDGE_X) < 18 && z > BRIDGE_NORTH && z < BRIDGE_SOUTH) return false;
		for (Mill one : LANDMARKS) if (one.near((int) x, (int) z)) return false;
		return true;
	}

	private static Mat aqueduct(int x, int y, int z) {
		int side = Math.abs(x - BRIDGE_X), span = Math.floorDiv(z, SPAN), in = Math.floorMod(z, SPAN);
		if (side > 4 || z < BRIDGE_NORTH || z > BRIDGE_SOUTH || y > BRIDGE_TOP + 2) return Mat.AIR;
		boolean pier = in < 4;
		if (hash(span, 0, 50) < 0.42) { // this arch came down, the pier may still stand
			double left = GROUND + 24 * hash(span, 1, 51) + 5 * noise(x / 2.0, z / 2.0, 52);
			if (!pier && Math.min(in - 3, SPAN - in) > 1 + 3 * noise(y / 2.0, x / 2.0, 53) || y > left && pier && hash(span - 1, 0, 50) < 0.42) return Mat.AIR;
		}
		int up = BRIDGE_TOP - y;
		if (up < 0) return side == 4 && hash(x, z, 54) < 0.8 ? Mat.WALL : Mat.AIR;
		if (up == 0) return side == 4 ? Mat.TRIM : Mat.FLOOR;
		if (side == 4 && up < 3) return Mat.TRIM;
		if (side > 2) return Mat.AIR;
		double middle = in - 10.5, arch = 7 * 7 - middle * middle;
		boolean opening = !pier && (y < BRIDGE_TOP - 9 || arch > 0 && up - 2 > 7 - Math.sqrt(arch));
		if (opening) return Mat.AIR;
		return hash(x * 31 + y, z, 55) < 0.25 ? Mat.WALL_WORN : Mat.WALL;
	}

	// ------------------------------------------------------------------ the moon

	/** A lump of the moon: a ball cut flat where it broke, pale outside and dark within. */
	private record Lump(double x, double y, double z, double radius, int seed) {

		Mat at(int bx, int by, int bz) {
			double dx = bx - x, dy = by - y, dz = bz - z, far = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double skin = radius * (0.80 + 0.24 * noise((bx + by * 0.6) / 3.2 + seed, (bz - by * 0.7) / 3.2, 82));
			if (far > skin) return Mat.AIR;
			double cut = 9;
			for (int i = 0; i < 4; i++) {
				double a = Math.PI * 2 * hash(seed, i, 83), up = 1.6 * hash(seed, i, 84) - 0.8, flat = Math.sqrt(1 - up * up);
				cut = Math.min(cut, radius * (0.42 + 0.3 * hash(seed, i, 85)) - (dx * Math.cos(a) * flat + dy * up + dz * Math.sin(a) * flat));
			}
			if (cut < 0) return Mat.AIR;
			return cut < 1.6 && skin - far > 1 ? Mat.MOON_DARK : Mat.MOON;
		}
	}

	/** Hanging in the air, but neither above the sundial nor where ships come and go. */
	private static Lump hanging(int cx, int cz) {
		if (hash(cx, cz, 80) > 0.6) return null;
		double x = (cx + 0.25 + 0.5 * hash(cx, cz, 86)) * DEBRIS, z = (cz + 0.25 + 0.5 * hash(cx, cz, 87)) * DEBRIS, size = hash(cx, cz, 88);
		if (Math.abs(x) < 40 && z > -84 && z < 120) return null;
		return new Lump(x, 116 + 52 * hash(cx, cz, 89), z, 2.6 + 11 * size * size * size, cx * 131 + cz);
	}

	/** One that did come down, in the hole it made. */
	private static Lump fallen(int cx, int cz) {
		double x = (cx + 0.2 + 0.6 * hash(cx, cz, 90)) * CRATERS, z = (cz + 0.2 + 0.6 * hash(cx, cz, 91)) * CRATERS;
		if (hash(cx, cz, 92) < 0.35 || Math.hypot(x, z) < 110 || Math.hypot(x - Wreck.X, z - Wreck.Z) < 90 || Math.abs(x - BRIDGE_X) < 40) return null;
		return new Lump(x, GROUND - 4, z, 6 + 7 * hash(cx, cz, 93), cx * 17 + cz * 5);
	}

	// ------------------------------------------------------------------ the wreck

	/** A ship in the shape of a ring, around a spindle on three arms: it lies tilted, half in the sand, one part of the ring gone. */
	public static final class Wreck {

		public static final int X = -86, Z = 70;
		private static final double Y = GROUND + 5, RADIUS = 22, WIDE = 6, HIGH = 5, REACH = RADIUS + 14, FLOOR = -1.9;
		/** The way it rises, and how steeply. */
		private static final double RISE = Math.toRadians(-125), TILT = Math.toRadians(14);
		private static final double NX = -Math.sin(TILT) * Math.cos(RISE), NY = Math.cos(TILT), NZ = -Math.sin(TILT) * Math.sin(RISE);
		/** The broken part: from here, over so many degrees. One walks in at its first end. */
		private static final double GAP = -8, GONE = 74;
		/** Where the chests are along the ring, in degrees; the last is in the spindle. */
		private static final int[] CHESTS = {-60, -140, 160};

		private Wreck() {
		}

		/** Null outside of it. */
		static Mat at(int bx, int by, int bz) {
			double dx = bx - X, dy = by - Y, dz = bz - Z, h = dx * NX + dy * NY + dz * NZ;
			if (h < -7 || h > 22) return null;
			double r = Math.sqrt(Math.max(0, dx * dx + dy * dy + dz * dz - h * h));
			if (r > REACH) return null;
			double angle = Math.toDegrees(Math.atan2(dz, dx)), past = Math.floorMod((long) ((angle - GAP) * 100), 36000L) / 100.0;
			boolean ring = past > GONE + 6 * noise(h / 2, r / 2, 101) && past < 360 - 6 * noise(h / 2 + 9, r / 2, 101);
			double m = Math.cbrt(Math.pow(Math.abs(r - RADIUS) / WIDE, 3) + Math.pow(Math.abs(h) / HIGH, 3));
			// The three arms, and the spindle they hold.
			double arm = Math.round((angle - 100) / 120) * 120 + 100, off = Math.toRadians(turn(angle - arm)), across = Math.abs(Math.sin(off)) * r, tube = Math.hypot(across, h);
			boolean along = r < RADIUS - 3 && Math.abs(off) < 1;
			double core = h > 6 ? 5.4 * (1 - (h - 6) / 15) : h < -4 ? 5.4 * (1 + (h + 4) / 4) : 5.4;
			boolean inside = ring && m < 0.80 || along && tube < 2.3 && r > 3 || r < 4.2 && h > -3 && h < 5.5;
			if (inside) {
				if (h < FLOOR) return Mat.DECK;
				return ring && m > 0.70 && h > 0 && Math.abs(turn(past % 36 - 18)) * r < 60 && Math.abs(r - RADIUS) < 1 ? Mat.LAMP : Mat.AIR;
			}
			if (r < core || along && tube < 3.3) return worn(bx, by, bz, Mat.HULL);
			if (!ring) return null;
			double rib = Math.abs(past % 20 - 10) * r * Math.PI / 180;
			if (m <= 1.13 && rib < 0.9) return Mat.FRAME;
			if (m <= 1) {
				boolean window = r > RADIUS + 3 && Math.abs(h - 0.8) < 0.9 && rib > 1.8;
				return window || noise(angle / 5, h / 2.5 + r / 4, 102) > 0.86 ? Mat.AIR : worn(bx, by, bz, Mat.HULL);
			}
			// Fins all around, like the points of a crown laid flat.
			double fin = Math.abs(past % 40 - 10) * r * Math.PI / 180, out = r - RADIUS - WIDE + 1;
			return out > 0 && fin < 0.9 && h > -1 + out * 0.3 && h < 3 + out * 0.75 && out < 8 ? Mat.FRAME : null;
		}

		private static Mat worn(int x, int y, int z, Mat mat) {
			return noise((x + y) / 4.0, (z - y) / 4.0, 103) > 0.62 ? Mat.HULL_WORN : mat;
		}

		/** Where the chests stand: x, y, z. */
		public static List<int[]> chests() {
			List<int[]> all = new ArrayList<>();
			for (int angle : CHESTS) all.add(standing((int) Math.round(X + (RADIUS + 2) * Math.cos(Math.toRadians(angle))), (int) Math.round(Z + (RADIUS + 2) * Math.sin(Math.toRadians(angle)))));
			all.add(standing(X, Z));
			return all;
		}

		private static int[] standing(int x, int z) {
			for (int y = GROUND - 8; y < GROUND + 16; y++) if (at(x, y, z) == Mat.AIR && at(x, y - 1, z) == Mat.DECK) return new int[]{x, y, z};
			throw new IllegalStateException("no floor in the wreck at " + x + " " + z);
		}
	}

	/** How far that is from the line the wreck ploughed as it came down, from the west. */
	private static double furrow(double x, double z) {
		double ax = Wreck.X, az = Wreck.Z, dx = -0.94, dz = 0.34, t = Math.clamp((x - ax) * dx + (z - az) * dz, 0, 120);
		return Math.hypot(x - ax - dx * t, z - az - dz * t) + t * 0.04;
	}

	// ------------------------------------------------------------------ all of it

	/** One column, worked out once. */
	public static final class Column {
		private final int x, z;
		private final double height, middle;
		private final boolean wreck, bridge, rubble;
		private final List<Mill> mills;
		private final List<Tower> towers = new ArrayList<>(2);
		private final List<Lump> lumps = new ArrayList<>(2);
		private final int top;

		private Column(int x, int z) {
			this.x = x;
			this.z = z;
			middle = Math.hypot(x, z);
			mills = mills(x, z);
			wreck = Math.hypot(x - Wreck.X, z - Wreck.Z) < Wreck.REACH + 6;
			bridge = Math.abs(x - BRIDGE_X) <= 4 && z >= BRIDGE_NORTH && z <= BRIDGE_SOUTH;
			double h = dunes(x, z), high = 0, heap = 0;
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
				Tower one = Tower.in(Math.floorDiv(x, BLOCK) + i, Math.floorDiv(z, BLOCK) + j);
				if (one == null) continue;
				if (one.near(x, z)) {
					towers.add(one);
					high = Math.max(high, one.base + (one.down ? one.half * 2 : one.tall) + 2);
				}
				double d = Math.hypot(x - one.x, z - one.z) - one.half;
				if (d < 7) heap = Math.max(heap, (1 - Math.max(0, d) / 7) * 4 * noise(x / 3.0, z / 3.0, 44));
			}
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
				add(hanging(Math.floorDiv(x, DEBRIS) + i, Math.floorDiv(z, DEBRIS) + j));
				add(fallen(Math.floorDiv(x, CRATERS) + i, Math.floorDiv(z, CRATERS) + j));
			}
			for (Lump one : lumps) high = Math.max(high, one.y + one.radius * 1.1);
			for (Mill one : mills) high = Math.max(high, one.y + one.reach());
			if (wreck) high = Math.max(high, GROUND + 34);
			if (bridge) high = Math.max(high, BRIDGE_TOP + 2);
			if (middle < 52) high = Math.max(high, GROUND + 40);
			rubble = heap > 0.9;
			height = h + heap;
			top = Math.min(HIGHEST, (int) Math.ceil(Math.max(high, height)));
		}

		private void add(Lump one) {
			if (one != null && Math.hypot(x - one.x, z - one.z) < one.radius * 1.1) lumps.add(one);
		}

		/** Nothing above it. */
		public int top() {
			return top;
		}

		public Mat at(int y) {
			if (y <= LOWEST) return Mat.BEDROCK;
			if (y > top) return Mat.AIR;
			if (wreck) {
				Mat mat = Wreck.at(x, y, z);
				if (mat != null) return mat;
			}
			Mat built = square(x, y, z, middle);
			if (built != null) return built;
			for (Mill one : mills) {
				Mat mat = one.at(x, y, z);
				if (mat != Mat.AIR) return mat;
			}
			for (Tower one : towers) {
				Mat mat = one.at(x, y, z);
				if (mat != null && (mat != Mat.AIR || y >= height)) return mat;
			}
			if (bridge) {
				Mat mat = aqueduct(x, y, z);
				if (mat != Mat.AIR) return mat;
			}
			for (Lump one : lumps) {
				Mat mat = one.at(x, y, z);
				if (mat != Mat.AIR) return mat;
			}
			return y < height ? ground(y) : Mat.AIR;
		}

		private Mat ground(int y) {
			if (rubble && y > height - 3) return hash(x * 31 + y, z, 45) < 0.5 ? Mat.RUBBLE : Mat.WALL_WORN;
			if (height > GROUND + 9 && y > GROUND + 3) { // the cliffs show their layers
				int layer = Math.floorMod(y + (int) (3 * noise(x / 40.0, z / 40.0, 14)), 11);
				return layer < 2 ? Mat.BAND_DARK : layer < 6 ? Mat.BAND : Mat.SANDSTONE;
			}
			return y > height - 4 ? Mat.SAND : y > height - 9 ? Mat.SANDSTONE : Mat.ROCK;
		}
	}

	public static Column column(int x, int z) {
		return new Column(x, z);
	}

	/** The sundial, its needle and its broken columns, the way to it and the place where ships land. Null elsewhere. */
	private static Mat square(int x, int y, int z, double r) {
		if (r > 52 && Math.abs(z - LAND_Z) > PAD + 1) return null;
		if (y == GROUND - 1) {
			if (r <= DIAL + 1.5) {
				if (r > DIAL - 0.5 || Math.abs(r - 20) < 0.7 || r < 3) return Mat.DARK_INLAY;
				double line = Math.toDegrees(Math.atan2(z, x));
				double off = Math.abs(turn(line - Math.round(line / 15) * 15)) * r * Math.PI / 180;
				if (r > 20 && off < 0.8 || r < 20 && r > 8 && Math.round(line / 15) % 6 == 0 && off < 1.1) return Mat.INLAY;
				return noise(x / 5.0, z / 5.0, 110) > 0.74 ? Mat.SAND : Mat.PAVING;
			}
			double pad = Math.hypot(x - LAND_X, z - LAND_Z);
			if (pad <= PAD) return pad > PAD - 1.2 || Math.abs(pad - 5) < 0.6 ? Mat.DARK_INLAY : noise(x / 4.0, z / 4.0, 111) > 0.7 ? Mat.SAND : Mat.PAVING;
			if (Math.abs(x) <= 3 && z > 0 && z < LAND_Z) return noise(x / 3.0, z / 4.0, 112) > 0.62 ? Mat.SAND : Mat.PAVING;
		}
		if (y < GROUND) return null;
		// The needle of the dial: a slanting blade, north of it.
		if (Math.abs(x) <= 1 && z <= -DIAL - 3 && z >= -DIAL - 21) {
			double from = -DIAL - 3 - z, up = y - GROUND;
			if (up < 6 + from * 1.7 - 3 * noise(z / 2.0, y / 2.0, 113) && up > (from - 9) * 2.6 && up < 34) return x == 0 || up % 9 == 0 ? Mat.WALL : Mat.TRIM;
		}
		// Columns around it, none in the way of the path nor of the needle.
		if (r > DIAL + 2 && r < DIAL + 9) {
			double angle = Math.toDegrees(Math.atan2(z, x)), at = Math.round((angle - 11.25) / 22.5) * 22.5 + 11.25, a = Math.toRadians(at);
			double off = Math.hypot(x - Math.cos(a) * (DIAL + 5.5), z - Math.sin(a) * (DIAL + 5.5));
			double tall = 3 + 15 * hash((int) (at * 2), 0, 114);
			int up = y - GROUND;
			if (up < tall + noise(x, z, 115) * 2 && off < (up == 0 || up == 15 ? 2.3 : 1.45)) return up == 0 || up == 15 ? Mat.TRIM : hash(x * 31 + y, z, 116) < 0.3 ? Mat.WALL_WORN : Mat.WALL;
		}
		return null;
	}

	/** The sand, before anything is built on it. */
	private static double dunes(int x, int z) {
		double h = GROUND - 3 + 9 * noise(x / 52.0 + 0.7 * noise(z / 40.0, x / 70.0, 3), z / 34.0, 1) + 1.6 * noise(x / 9.0, z / 7.0, 2);
		// Table mountains, far from where one arrives.
		double far = Math.clamp((Math.hypot(x, z) - 190) / 90, 0, 1), table = noise(x / 95.0, z / 95.0, 4) + 0.12 * noise(x / 17.0, z / 17.0, 5);
		if (far > 0 && table > 0.66) h += far * (Math.min(1, (table - 0.66) / 0.05) * 16 + Math.min(1, Math.max(0, table - 0.80) / 0.05) * 14);
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			Lump one = fallen(Math.floorDiv(x, CRATERS) + i, Math.floorDiv(z, CRATERS) + j);
			if (one == null) continue;
			double d = Math.hypot(x - one.x, z - one.z) / (one.radius * 2.4);
			if (d < 1.4) h = d < 1 ? blend(h, GROUND - 7 + 11 * d * d, d, 0.8, 1) + (d > 0.8 ? 3 * (d - 0.8) / 0.2 : 0) : h + 3 * (1.4 - d) / 0.4;
		}
		double furrow = furrow(x, z);
		if (furrow < 16) h += furrow < 8 ? -4.5 * (1 - furrow / 8) : 2.4 * Math.sin((furrow - 8) / 8 * Math.PI);
		h = blend(h, GROUND + 0.5, Math.hypot(x - Wreck.X, z - Wreck.Z), 22, 42);
		h = blend(h, GROUND, Math.hypot(x, z), DIAL + 10, DIAL + 30);
		h = blend(h, GROUND, Math.hypot(x - LAND_X, z - LAND_Z), PAD + 4, PAD + 22);
		return Math.abs(x) < 14 && z > 0 && z < LAND_Z ? blend(h, GROUND, Math.abs(x), 5, 14) : h;
	}

	/** -180 to 180. */
	private static double turn(double degrees) {
		return degrees - 360 * Math.floor((degrees + 180) / 360);
	}
}
