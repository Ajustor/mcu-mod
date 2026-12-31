package com.mcumod.phases.phase3.morag;

import static com.mcumod.phases.phase3.vormir.VormirPlan.blend;
import static com.mcumod.phases.phase3.vormir.VormirPlan.hash;
import static com.mcumod.phases.phase3.vormir.VormirPlan.noise;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands where on Morag, as a pure function of the coordinates: no game class here, like {@code TitanPlan}.
 * <p>
 * A dark sea, cliffs of prismarine and dark stone, stacks the waves have eaten away, organs of basalt, ruins on the bottom. In the
 * middle a basin with a rim of rock around it, the only water the tide moves ({@link Tide}); north of it the cliff the temple is cut in
 * ({@link DrownedTemple}), south of it the island where ships come down.
 */
public final class MoragLand {

	/** How much of its block a material fills. */
	private enum Room {
		/** All of it. */
		FULL,
		/** Some: water goes in as well. */
		PART,
		/** None, or nearly: one walks through it. */
		NONE
	}

	public enum Mat {
		AIR(Room.NONE), BEDROCK, PRISMARINE, TUFF, DEEPSLATE, BASALT, SMOOTH_BASALT, BLACKSTONE, SAND, GRAVEL, CLAY, MOSS,
		BRICK, DARK, CRACKED, LANTERN, RUNE, BONE_X, BONE_Y, BONE_Z,
		FIELD_X(Room.NONE), FIELD_Z(Room.NONE), PLATE(Room.NONE),
		/** Water that no tide moves. */
		POOL(Room.NONE), FALL(Room.NONE),
		STEP_N(Room.PART), STEP_S(Room.PART), STEP_E(Room.PART), STEP_W(Room.PART), OVER_E(Room.PART), OVER_W(Room.PART),
		SLAB(Room.PART), SLAB_TOP(Room.PART), POST(Room.PART), CHAIN(Room.PART), SOUL_LANTERN(Room.PART), SOUL_HANGING(Room.PART),
		SKULL(Room.PART), WEB(Room.NONE), POT(Room.PART), LECTERN(Room.PART), SIGN(Room.NONE), CAMPFIRE(Room.PART), RUG(Room.NONE), BARREL, CHEST(Room.PART), STAND(Room.PART);

		private final Room room;

		Mat() {
			this(Room.FULL);
		}

		Mat(Room room) {
			this.room = room;
		}

		/** Neither water nor anybody gets in. */
		public boolean full() {
			return room == Room.FULL;
		}

		/** One walks through it. */
		public boolean open() {
			return room == Room.NONE;
		}
	}

	public static final int LOWEST = 16, HIGHEST = 150;
	/** Where feet are on the island of the ships, two blocks above the sea. */
	public static final int SHORE = Tide.HIGH + 2;
	public static final int LAND_X = 0, LAND_Z = 96, PAD = 13;
	/** The basin, a square with round corners. */
	private static final double BASIN_X = 30, BASIN_Z = 33, BASIN_MIDDLE = 29;
	/** The front of the cliff. */
	static final int FACE = -4;
	private static final int STACKS = 68, RUINS = 124;

	private MoragLand() {
	}

	// ------------------------------------------------------------------ around the temple

	/** How many blocks outside of the basin that is, about; less than 0 inside. */
	private static double beyond(double x, double z) {
		double u = Math.abs(x) / BASIN_X, v = Math.abs(z - BASIN_MIDDLE) / BASIN_Z;
		return (Math.pow(u * u * u * u + v * v * v * v, 0.25) - 1) * BASIN_X + 3 * (noise(x / 7, z / 7, 11) - 0.5);
	}

	/** Whether the tide moves the water there, but for the temple itself. */
	static boolean basin(int x, int z) {
		return z > FACE && z < 64 && beyond(x, z) < 0;
	}

	/** From the way out of the temple to the ships, above the sea whatever the tide does. */
	private static final double[][] PATH = {{37, -45}, {43, -40}, {44, -27}, {39, -12}, {36, 2}, {36, 30}, {33, 48}, {24, 63}, {13, 74}, {0, 82}};

	private static double path(double x, double z) {
		double best = 99;
		if (x < -8 || x > 56 || z < -58 || z > 94) return best;
		for (int i = 0; i + 1 < PATH.length; i++) {
			double ax = PATH[i][0], az = PATH[i][1], dx = PATH[i + 1][0] - ax, dz = PATH[i + 1][1] - az;
			double t = Math.clamp(((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz), 0, 1);
			best = Math.min(best, Math.hypot(x - ax - dx * t, z - az - dz * t));
		}
		return best;
	}

	/** The cliff of the temple: steep towards the basin, in steps as rock breaks, needles on top. */
	private static double cliff(int x, int z) {
		if (z > FACE || z < -104 || Math.abs(x) > 56) return 0;
		double in = Math.min(Math.min(42 - Math.abs(x), z + 92), Math.abs(x) < 31 ? 99 : (31 + 8 - Math.abs(x)) * 2.0 + (FACE - z) * 0.6) + 9 * (noise(x / 11.0, z / 11.0, 12) - 0.5) + 18 * (noise(x / 26.0, z / 26.0, 10) - 0.5);
		if (in <= 0) return 0;
		double top = 87 + 11 * noise(x / 15.0, z / 15.0, 13) + 4 * noise(x / 4.0, z / 4.0, 14) - Math.max(0, z + 16) * 0.35;
		top -= Math.floorMod((int) top, 4) * 0.8;
		return Math.max(needle(x, z), 40 + (top - 40) * Math.min(1, 0.45 + in / 13));
	}

	/** Basalt that grows out of the cliff. */
	private static double needle(int x, int z) {
		double best = 0;
		for (int i = 0; i < 9; i++) {
			double nx = -34 + 68 * hash(i, 1, 15), nz = -84 + 56 * hash(i, 2, 15), r = 3 + 4 * hash(i, 3, 15), tall = 104 + 32 * hash(i, 4, 15), d = Math.hypot(x - nx, z - nz);
			if (d < r) best = Math.max(best, tall - 26 * d / r - 6 * hash(Math.floorDiv(x, 2), Math.floorDiv(z, 2), 16));
		}
		return best;
	}

	/** Rocks around the basin, then down to the bottom of the sea. */
	private static double rim(int x, int z) {
		if (z < FACE - 20 || z > 90 || Math.abs(x) > 62) return 0;
		double out = beyond(x, z);
		if (out < 0 && z > FACE) return 0;
		double crest = SHORE + 0.5 + 6 * Math.pow(noise(x / 6.0, z / 6.0, 17), 2) + 5 * Math.pow(noise(x / 17.0, z / 17.0, 18), 3);
		return out < 9 ? crest : crest - (out - 9) * 2.1;
	}

	private static double island(int x, int z) {
		double d = Math.hypot((x - LAND_X) * 0.92, z - LAND_Z);
		if (d > 60) return 0;
		double land = SHORE + 0.4 + (d > PAD + 7 ? 5 * noise(x / 8.0, z / 8.0, 19) * Math.min(1, (d - PAD - 7) / 6) : 0);
		return d < 25 ? land : land - (d - 25) * 1.5 - 6 * noise(x / 5.0, z / 5.0, 20) * Math.min(1, (d - 25) / 6);
	}

	/** Far enough from all that for the sea to do as it likes. */
	private static boolean free(double x, double z, double room) {
		return Math.hypot(x, z + 46) > 74 + room && Math.hypot(x, z - 28) > 58 + room && Math.hypot(x - LAND_X, z - LAND_Z) > 46 + room;
	}

	// ------------------------------------------------------------------ the open sea

	/** A tower of rock the waves have eaten away at its foot. */
	private record Stack(double x, double z, double radius, double top, int seed) {

		static Stack in(int cx, int cz) {
			if (hash(cx, cz, 30) > 0.5) return null;
			double x = (cx + 0.2 + 0.6 * hash(cx, cz, 31)) * STACKS, z = (cz + 0.2 + 0.6 * hash(cx, cz, 32)) * STACKS, size = hash(cx, cz, 33);
			Stack one = new Stack(x, z, 5 + 8 * size, Tide.HIGH + 9 + 36 * hash(cx, cz, 34) * (0.5 + size / 2), cx * 131 + cz);
			return free(x, z, one.radius) ? one : null;
		}

		boolean near(int bx, int bz) {
			return Math.hypot(bx - x, bz - z) < radius * 1.6 + 2;
		}

		boolean at(int bx, int by, int bz) {
			double up = by - Tide.HIGH;
			if (by > top + 3 * noise(bx / 3.0 + seed, bz / 3.0, 35) - 1) return false;
			// Broad at the bottom, thin where the waves are, broad again, then narrower and narrower.
			double wide = up < 0 ? 1.0 - up * 0.025 : up < 5 ? 0.66 + 0.34 * Math.pow(Math.abs(up - 1.5) / 3.5, 2) : 1.02 - 0.45 * (up - 5) / (top - Tide.HIGH);
			double turn = Math.atan2(bz - z, bx - x), lumps = 0.84 + 0.36 * noise(turn * 2.2 + seed, by / 7.0, 36);
			return Math.hypot(bx - x, bz - z) < radius * wide * lumps;
		}
	}

	private static final List<Stack> LANDMARKS = List.of(new Stack(-58, 44, 7, 92, 1), new Stack(-70, 76, 9, 84, 2), new Stack(66, 82, 8, 98, 3), new Stack(47, 122, 5, 79, 4),
			new Stack(-49, 133, 11, 104, 5), new Stack(74, 30, 6, 80, 6), new Stack(-66, -8, 6, 88, 7));

	/** What is left of something round, with columns, on the bottom of the sea or just above the water. */
	record Ruin(int x, int z, int floor, int seed) {

		static final int WIDE = 7;

		static Ruin in(int cx, int cz) {
			if (hash(cx, cz, 40) > 0.6) return null;
			int x = (int) ((cx + 0.2 + 0.6 * hash(cx, cz, 41)) * RUINS), z = (int) ((cz + 0.2 + 0.6 * hash(cx, cz, 42)) * RUINS);
			return free(x, z, 14) ? new Ruin(x, z, hash(cx, cz, 43) < 0.55 ? Tide.HIGH + 1 : Tide.HIGH - 5 - (int) (7 * hash(cx, cz, 44)), cx * 57 + cz) : null;
		}

		/** Those that may be there. */
		static List<Ruin> around(int x, int z) {
			List<Ruin> all = new ArrayList<>(1);
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
				Ruin one = in(Math.floorDiv(x, RUINS) + i, Math.floorDiv(z, RUINS) + j);
				if (one != null) all.add(one);
			}
			return all;
		}

		boolean near(int bx, int bz) {
			return Math.abs(bx - x) <= WIDE + 1 && Math.abs(bz - z) <= WIDE + 1;
		}

		/** Null where it says nothing. */
		Mat at(int bx, int by, int bz) {
			double d = Math.hypot(bx - x, bz - z);
			if (d > WIDE + 0.6) return null;
			boolean gone = noise(bx / 3.0 + seed, bz / 3.0, 45) > 0.66 && d > 2.5;
			if (by < floor) return gone && by > floor - 4 ? null : by == floor - 1 ? d > WIDE - 0.7 || Math.abs(d - 3) < 0.5 ? Mat.DARK : Mat.BRICK : by == floor - 2 && d < 1 ? Mat.LANTERN : d > WIDE - 1.5 ? Mat.BRICK : Mat.TUFF;
			if (by == floor && bx == x && bz == z) return Mat.BARREL;
			double turn = Math.round((Math.toDegrees(Math.atan2(bz - z, bx - x)) - 15) / 60) * 60 + 15, a = Math.toRadians(turn);
			int tall = 2 + (int) (12 * Math.pow(hash(seed, (int) turn, 46), 1.4)), px = (int) Math.round(Math.cos(a) * 5.3), pz = (int) Math.round(Math.sin(a) * 5.3), up = by - floor;
			boolean column = bx - x >= px && bx - x <= px + 1 && bz - z >= pz && bz - z <= pz + 1;
			if (!column || gone || up >= tall + (int) (3 * hash(bx, bz, 47)) - 1) return null;
			return up == 0 || up == 9 ? Mat.DARK : Mat.BRICK;
		}
	}

	/** The bottom of the sea, and the cliffs that come out of it further away. */
	private static double sea(int x, int z) {
		double h = 38 + 11 * noise(x / 58.0, z / 58.0, 1) + 3 * noise(x / 13.0, z / 13.0, 2);
		double far = Math.clamp((Math.hypot(x, (z - 20) * 0.9) - 135) / 55, 0, 1);
		if (far <= 0) return h;
		double land = 0.78 * noise(x / 118.0 + 0.4 * noise(z / 60.0, x / 60.0, 6), z / 118.0, 3) + 0.22 * noise(x / 33.0, z / 33.0, 4);
		if (land < 0.56) return h;
		double top = Tide.HIGH + 3 + 8 * Math.floor(5 * noise(x / 40.0, z / 40.0, 5) * Math.min(1, (land - 0.56) / 0.16)) + 3 * noise(x / 6.0, z / 6.0, 7);
		return blend(h, top, 0.60 - land, 0, 0.04) * far + h * (1 - far);
	}

	/** Basalt as it grows, side by side, each a little higher or lower than the next. Less than 0 where there is none. */
	private static double organ(int x, int z) {
		double c = noise(x / 46.0, z / 46.0, 8);
		if (c < 0.74 || !free(x, z, 6)) return -1;
		int row = Math.floorDiv(z, 3), cell = Math.floorDiv(x + (row & 1), 3);
		return Tide.HIGH - 10 + 38 * Math.min(1, (c - 0.74) / 0.18) + 9 * hash(cell, row, 9);
	}

	// ------------------------------------------------------------------ all of it

	/** One column, worked out once. */
	public static final class Column {
		private final int x, z, top;
		private final double height;
		private final boolean basin, cliff, pathway;
		private final double organ;
		private final List<Stack> stacks = new ArrayList<>(2);
		private Ruin ruin;

		private Column(int x, int z) {
			this.x = x;
			this.z = z;
			basin = basin(x, z);
			double h = sea(x, z), way = path(x, z);
			organ = organ(x, z);
			double high = Math.max(h, organ);
			cliff = !basin && cliff(x, z) > h;
			if (basin) h = floor(x, z);
			else {
				h = Math.max(Math.max(h, organ), Math.max(cliff(x, z), Math.max(rim(x, z), island(x, z))));
				if (way < 7) {
					h = Math.max(h, SHORE - Math.max(0, way - 2.6) * 1.8);
					h = Math.min(h, SHORE + Math.max(0, way - 2.4) * 7);
				}
				if (Math.abs(x) < 9 && z > 60 && z < LAND_Z) h = blend(h, SHORE, Math.abs(x), 4.6, 9);
				double pad = Math.hypot(x - LAND_X, z - LAND_Z);
				if (pad < PAD + 5) h = SHORE;
			}
			pathway = !basin && way < 2.4 && Math.round(h) == SHORE;
			high = Math.max(high, h);
			for (Stack one : LANDMARKS) if (one.near(x, z)) stacks.add(one);
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
				Stack one = Stack.in(Math.floorDiv(x, STACKS) + i, Math.floorDiv(z, STACKS) + j);
				if (one != null && one.near(x, z)) stacks.add(one);
			}
			for (Ruin old : Ruin.around(x, z)) if (old.near(x, z)) ruin = old;
			for (Stack one : stacks) high = Math.max(high, one.top + 3);
			if (ruin != null) high = Math.max(high, ruin.floor + 18);
			if (DrownedTemple.covers(x, z)) high = Math.max(high, DrownedTemple.TOP);
			height = Math.round(h);
			top = Math.min(HIGHEST, (int) Math.ceil(high));
		}

		/** Nothing above it, but for the sea. */
		public int top() {
			return top;
		}

		/** What is there without the sea: air where there is only water. */
		public Mat at(int y) {
			if (y <= LOWEST) return Mat.BEDROCK;
			if (y > top) return Mat.AIR;
			Mat built = DrownedTemple.at(x, y, z);
			if (built != null) return built;
			built = pad(x, y, z);
			if (built != null) return built;
			if (ruin != null) {
				built = ruin.at(x, y, z);
				if (built != null) return built;
			}
			if (y < height) return ground(y);
			for (Stack one : stacks) if (one.at(x, y, z)) return rock(x, y, z);
			return Mat.AIR;
		}

		/** Whether the sea is there when it is high. */
		public boolean wet(int y) {
			if (y >= Tide.HIGH || y <= LOWEST) return false;
			Mat mat = at(y);
			return !mat.full() && mat != Mat.POOL && mat != Mat.FALL;
		}

		private Mat ground(int y) {
			if (height <= organ + 1 && y > height - 26) return Mat.BASALT;
			if (y < height - 4 || cliff && y < height - 1) return rock(x, y, z);
			double soil = noise(x / 6.0, z / 6.0, 21);
			if (pathway && y == SHORE - 1) return hash(x, z, 22) < 0.45 ? Mat.BRICK : hash(x, z, 23) < 0.4 ? Mat.GRAVEL : Mat.TUFF;
			if (height > Tide.HIGH) return y == (int) height - 1 && soil > 0.7 && !cliff ? Mat.MOSS : y == (int) height - 1 && soil < 0.3 ? Mat.GRAVEL : rock(x, y, z);
			return soil < 0.32 ? Mat.SAND : soil < 0.55 ? Mat.GRAVEL : soil < 0.68 ? Mat.CLAY : rock(x, y, z);
		}
	}

	/** Around there: where the barrels of the ruins of the open sea are. */
	public static int[][] ruins(int x, int z) {
		return Ruin.around(x, z).stream().map(one -> new int[]{one.x, one.floor, one.z}).toArray(int[][]::new);
	}

	public static Column column(int x, int z) {
		return new Column(x, z);
	}

	/** Green where the sea has been, darker and darker above. */
	private static Mat rock(int x, int y, int z) {
		int layer = y + (int) (9 * noise(x / 13.0, z / 13.0, 24)) - 4;
		double grain = hash(Math.floorDiv(x, 2) * 31 + Math.floorDiv(y, 2), Math.floorDiv(z, 2), 25);
		if (layer < Tide.HIGH + 2) return grain < 0.62 ? Mat.PRISMARINE : grain < 0.86 ? Mat.TUFF : Mat.DARK;
		if (layer < Tide.HIGH + 10) return grain < 0.2 ? Mat.PRISMARINE : grain < 0.66 ? Mat.TUFF : Mat.DEEPSLATE;
		return Math.floorMod(layer, 9) < 2 ? Mat.TUFF : grain < 0.5 ? Mat.DEEPSLATE : grain < 0.82 ? Mat.SMOOTH_BASALT : Mat.BLACKSTONE;
	}

	/** The bottom of the basin: pools stay in it when the sea is gone. */
	private static double floor(int x, int z) {
		double h = Tide.LOW - 0.6 + 3.6 * (noise(x / 8.0, z / 8.0, 26) - 0.55), wall = -beyond(x, z);
		if (wall < 4) h += (4 - wall) * 0.9;
		return Math.abs(x) < 7 ? blend(h, Tide.LOW, Math.abs(x), 2.6, 5) : h;
	}

	/** Where ships come down. Null elsewhere. */
	private static Mat pad(int x, int y, int z) {
		if (y != SHORE - 1) return null;
		double r = Math.hypot(x - LAND_X, z - LAND_Z);
		if (r > PAD + 0.5) return null;
		if (r > PAD - 1) return Math.floorMod(Math.round(Math.toDegrees(Math.atan2(z - LAND_Z, x - LAND_X))), 45L) < 5 ? Mat.RUNE : Mat.DARK;
		if (Math.abs(r - 6) < 0.6) return Mat.DARK;
		return noise(x / 4.0, z / 4.0, 27) > 0.72 ? Mat.GRAVEL : hash(x, z, 28) < 0.2 ? Mat.CRACKED : Mat.BRICK;
	}
}
