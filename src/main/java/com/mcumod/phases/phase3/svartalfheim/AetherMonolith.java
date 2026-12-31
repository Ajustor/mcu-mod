package com.mcumod.phases.phase3.svartalfheim;

import static com.mcumod.phases.phase3.vormir.VormirPlan.hash;
import static com.mcumod.phases.phase3.vormir.VormirPlan.noise;

import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan.Mat;
import java.util.ArrayList;
import java.util.List;

/**
 * Where the Aether was hidden: the stone of {@code MonolithPlan} as it is in its own world, three times as tall. Split from its point to
 * its foot, one half snapped, and what it holds pouring out in between. No game class here.
 * <p>
 * One goes between the two halves, or around them: behind, under a slab that fell across, a stair leads down. A vestibule, a room on
 * each side, and the hall, tall and narrow, with the Aether right under where the stone is split.
 */
final class AetherMonolith {

	private static final int GROUND = SvartalfPlan.GROUND;
	/** Nothing of it is further than that, nor higher. */
	static final int REACH = 50, TOP = GROUND + 74;
	/** Where feet are down there. */
	static final int FLOOR = GROUND - 22;
	/** What the Aether waits in, right in the middle. */
	static final int ALTAR = FLOOR + 1;
	/** What holds the stones that move. */
	static final int HEART = GROUND + 24;
	/** The stair: its first step, and how wide on each side of its middle. */
	static final int MOUTH = -42;
	private static final int STAIR = 2;
	private static final double WEST = 60, EAST = 53, GAP_WEST = 3.8, GAP_EAST = 4.4, LEAN = Math.toRadians(4.5), THICK = 14.2, WIDE = 10.2, SNAPPED = 25;

	private AetherMonolith() {
	}

	/** Null where it says nothing. */
	static Mat at(int x, int y, int z) {
		if (y < GROUND && y > FLOOR - 3) {
			Mat mat = under(x, y, z);
			if (mat != null) return mat;
		}
		int up = y - GROUND;
		if (up < -5) return null;
		Mat mat = spire(x, up, z);
		if (mat != null) return mat;
		if (up < 0) return null;
		mat = gate(x, up, z);
		if (mat == null) mat = shard(x, up, z);
		if (mat != null) return mat;
		return glows(x, up, z) ? x == 0 && z == 0 && y == HEART ? Mat.HEART : Mat.LIGHT : null;
	}

	// ------------------------------------------------------------------ the stone

	private static Mat spire(int x, int up, int z) {
		if (Math.abs(z) > WIDE + 1 || Math.abs(x) > 34 || up > TOP - GROUND) return null;
		Mat mat = half(x, up, z, -1, GAP_WEST, LEAN, WEST, 0, 99);
		if (mat == null) mat = half(x, up, z, 1, GAP_EAST, LEAN, EAST, 0, SNAPPED);
		// The rest of it, higher and further than it was, and no longer straight.
		return mat != null ? mat : half(x + 1.5, up - 10, z, 1, GAP_EAST, LEAN + Math.toRadians(13), EAST, SNAPPED, 99);
	}

	private static Mat half(double x, double y, double z, int side, double gap, double lean, double tall, double from, double to) {
		// What broke did it along a slant.
		double at = y + (side * x - 9) * 0.45 + (noise(x / 5 + 60, z / 5, 81) - 0.5) * 4.5;
		if (at < from && from > 0 || at > to) return null;
		double dx = side * x - gap, u = dx * Math.cos(lean) - y * Math.sin(lean), v = dx * Math.sin(lean) + y * Math.cos(lean);
		double tapered = 1 - Math.max(0, v) / tall * 0.38, thick = THICK * tapered, wide = WIDE * tapered;
		double behind = u - (noise(z / 7 + side * 20, v / 8 + 30, 82) - 0.5) * 4.5 - (hash((int) Math.floor(v / 5) * side, (int) Math.floor(z / 4), 83) - 0.5) * 2;
		if (behind < 0 || u > thick || Math.abs(z) > wide || u / thick + Math.abs(z) / wide > 1.5) return null;
		// Whole, it had one point, right where it is split.
		if (v > tall - u * 1.25 - Math.abs(z) * 1.05) return null;
		int bx = (int) Math.floor(x), row = (int) Math.floor(v), bz = (int) z;
		double roll = hash(bx * 31 + row, bz, 84);
		if (behind < 1.6) {
			double run = Math.abs(noise(z / 3.4 + side * 40, v / 6 + 12, 85) - 0.5);
			return run < 0.09 ? Mat.VEIN : roll < 0.08 ? Mat.OBSIDIAN : roll < 0.6 ? Mat.RAW : Mat.BASALT;
		}
		// Rows of signs around it, and one long groove on the side that nobody broke.
		int band = Math.floorMod(row, 19);
		if (u / thick > 0.8 && Math.abs(z) / wide < 0.09 && v > 8 && v < tall * 0.62) return Mat.VEIN;
		if (row > 6 && (band == 12 || band == 13)) return roll < 0.12 ? Mat.BRICK_WORN : Mat.SIGN;
		if (row > 6 && (band == 11 || band == 14)) return Mat.BRICK;
		return noise((x + z) / 5, y / 6 + 70, 86) > 0.7 ? Mat.RAW : roll < 0.05 ? Mat.BRICK_WORN : Mat.STONE;
	}

	/** The Aether in the open air, between the two halves: in places as wide as they let it. */
	private static boolean glows(int x, int up, int z) {
		int far = Math.abs(x) + Math.abs(z), top = 50;
		if (up < 0 || up > top || x != 0 && z != 0 || far > 4) return false;
		if (far == 0) return true;
		double most = 1 - Math.abs(up - top * 0.5) / (top * 0.6), wisp = noise(up * 0.35 + (x > 0 ? 17 : x < 0 ? 34 : z > 0 ? 51 : 68), 2.5, 87);
		return up > 2 && wisp < most * 0.75 - (far - 1) * 0.16;
	}

	/** Two slabs of it that came down across the head of the stair, and hold each other. */
	private static Mat gate(int x, int up, int z) {
		if (z < MOUTH - 5 || z > MOUTH + 9 || up > 17) return null;
		double end = Math.max(0, up - 8) * 0.7 + 2 * hash(up, 3, 88);
		if (z < MOUTH - 5 + end * 0.6 || z > MOUTH + 9 - end) return null;
		double one = up - (x + 9.5) * 1.15, other = up - (9 - x) * 1.6;
		boolean leans = one > -0.6 && one < 1.9, holds = other > -0.6 && other < 2.4 && z < MOUTH + 3 && up < 11;
		if (!leans && !holds || Math.abs(x) <= STAIR && up < 6) return null;
		return leans && Math.abs(z - MOUTH - 1) < 1 && up > 5 ? Mat.VEIN : hash(x * 31 + up, z, 89) < 0.3 ? Mat.RAW : up % 6 == 5 ? Mat.SIGN : Mat.STONE;
	}

	/** Pieces of it driven into the ground all around, pointing away from it: neither where one fights, nor on the way. */
	private static Mat shard(int x, int up, int z) {
		double r = Math.hypot(x, z);
		if (r < 24 || up > 13) return null;
		for (int i = 0; i < 9; i++) {
			double way = Math.toRadians(100 + i * 41 + 14 * hash(i, 1, 90)), far = 27 + 14 * hash(i, 2, 90), sx = Math.sin(way) * far, sz = Math.cos(way) * far;
			if (Math.hypot(sx - SvartalfPlan.FIELD_X, sz - SvartalfPlan.FIELD_Z) < SvartalfPlan.FIELD + 9 || Math.abs(sx) < 14 && sz < 0) continue;
			double tall = 5 + 7 * hash(i, 3, 90), lean = up * 0.4, wide = 1 + tall * 0.13;
			double off = Math.max(Math.abs(x - sx - Math.sin(way) * lean), Math.abs(z - sz - Math.cos(way) * lean));
			if (off > wide * (1 - up / (tall + 1))) continue;
			double roll = hash(x * 31 + up, z, 91);
			return roll < 0.08 ? Mat.VEIN : roll < 0.6 ? Mat.STONE : Mat.RAW;
		}
		return null;
	}

	/** What covers the flat ground around it: plates, and the red that breaks them in long lines. Null for the ash of everywhere. */
	static Mat around(int x, int z) {
		double r = Math.hypot(x, z), way = Math.atan2(x, z);
		for (int i = 0; i < 8; i++) {
			// One towards the road, one towards the stair.
			double arm = i * Math.PI / 4 + (i % 4 == 0 ? 0 : 0.5 * (hash(i, 5, 92) - 0.5)) + (i % 4 == 0 ? 0.12 : 0.5) * (noise(r / 9, i * 7.3, 93) - 0.5) * Math.min(1, r / 14);
			double off = Math.abs(Math.sin((way - arm) / 2)) * 2 * r;
			if (off < 0.75 && hash(x, z, 94) > r / 95) return Mat.VEIN;
		}
		double worn = r / SvartalfPlan.PLACE + (noise(x / 9.0, z / 9.0, 95) - 0.5) * 0.7 + (hash(x, z, 96) - 0.5) * 0.12;
		if (worn > 0.82) return null;
		boolean joint = Math.abs(noise(x / 6.0 + 40, z / 6.0 - 20, 97) - 0.5) < 0.03;
		double plate = noise(x / 3.4, z / 3.4, 98);
		return joint ? Mat.ASH : worn < 0.34 && plate > 0.5 ? Mat.STONE : plate < 0.42 ? Mat.RAW : Mat.BASALT;
	}

	// ------------------------------------------------------------------ under it

	private static final int DOOR = -12, HALL_NORTH = -10, HALL_SOUTH = 12, HALL = 9, ENTRY_NORTH = -20, ENTRY = 5, SIDE_IN = 10, SIDE_OUT = 18, SIDE_NORTH = -21, SIDE_SOUTH = -13;

	/** Half of the width of the hall, that high: upright, then in to a point. */
	private static double wide(int f) {
		return f < 7 ? HALL : HALL - (f - 6) * 0.95;
	}

	/** Left empty. */
	private static boolean dug(int x, int y, int z) {
		int side = Math.abs(x), f = y - FLOOR;
		if (z >= MOUTH && z < ENTRY_NORTH) return side <= STAIR && y >= GROUND - (z - MOUTH) && y < Math.min(GROUND, GROUND + 5 - (z - MOUTH));
		if (f < 0) return false;
		if (z >= ENTRY_NORTH && z < DOOR) {
			if (side <= ENTRY && f <= 7 && side + Math.max(0, f - 5) <= ENTRY) return true;
			if (side > ENTRY && side < SIDE_IN) return Math.abs(z + 16) <= 1 && f <= (z == -16 ? 3 : 2);
		}
		if (side >= SIDE_IN && side <= SIDE_OUT && z >= SIDE_NORTH && z <= SIDE_SOUTH) {
			int edge = Math.min(Math.min(side - SIDE_IN, SIDE_OUT - side), Math.min(z - SIDE_NORTH, SIDE_SOUTH - z));
			return f <= 5 && edge >= f - 4;
		}
		if (z >= DOOR && z < HALL_NORTH) return side <= 1 && f <= 4 || side == 0 && f == 5;
		return z >= HALL_NORTH && z <= HALL_SOUTH && side <= wide(f) && HALL - side + Math.min(z - HALL_NORTH, HALL_SOUTH - z) >= 2;
	}

	private static Mat under(int x, int y, int z) {
		int side = Math.abs(x), f = y - FLOOR;
		if (side > SIDE_OUT + 2 || z < MOUTH - 1 || z > HALL_SOUTH + 2) return null;
		// The light goes up through the rock.
		if (dug(x, y, z)) return fitted(x, f, z);
		if (z >= MOUTH && z < ENTRY_NORTH && side <= STAIR && y == GROUND - 1 - (z - MOUTH)) return Mat.STEP;
		if (x == 0 && z == 0 && f > 0) return Mat.VEIN;
		boolean wall = false;
		for (int i = -1; i <= 1 && !wall; i++) for (int j = -1; j <= 1 && !wall; j++) for (int k = -1; k <= 1; k++) if (dug(x + i, y + j, z + k)) wall = true;
		if (!wall) return null;
		if (dug(x, y + 1, z) && f == -1) return floor(x, z);
		// The nine worlds in a line, on both walls of the hall.
		if (side == HALL + 1 && Math.abs(z) <= 4 && f >= 1 && f <= 3) return f == 2 ? Mat.SIGN : f == 3 && z % 2 == 0 ? Mat.VEIN : Mat.BRICK;
		double roll = hash(x * 31 + y, z, 71);
		if (Math.abs(noise((x + z * 0.8) / 4 + 15, (y - z * 0.2) / 4 + 40, 72) - 0.5) < 0.05) return Mat.VEIN;
		return roll < 0.5 ? Mat.BRICK : roll < 0.62 ? Mat.BRICK_WORN : roll < 0.85 ? Mat.STONE : Mat.TILE;
	}

	/** Dark plates, and red that comes from everywhere to one place. */
	private static Mat floor(int x, int z) {
		int side = Math.abs(x);
		if (z >= HALL_NORTH) {
			boolean run = z < 0 && side == 3 + (z + 10) / 4 || side + Math.abs(z) == 7 || z > 3 && side == 6 || z == 0 && side > 3;
			if (run) return Mat.VEIN;
		} else if (x == 0 && z >= ENTRY_NORTH && hash(x, z, 73) < 0.6) return Mat.VEIN;
		return Math.floorMod(x + z, 2) == 0 ? Mat.FLOOR : Mat.TILE;
	}

	private static Mat fitted(int x, int f, int z) {
		int side = Math.abs(x);
		if (z >= HALL_NORTH) {
			// Black arches from one side to the other, up to the point of the vault.
			if (Math.abs(z) % 4 == 0 && Math.abs(z) > 2 && Math.abs(z) < 12 && side == (int) Math.floor(wide(f))) return f == 0 || f == 6 ? Mat.STONE : f == 3 ? Mat.VEIN : Mat.BRICK;
			int from = Math.max(side, Math.abs(z));
			if (f == 0 && from <= 3) return from == 3 ? Mat.SLAB : side == 0 || z == 0 ? Mat.SIGN : Mat.STONE;
			if (x == 0 && z == 0) return f == ALTAR - FLOOR ? Mat.ALTAR : Mat.LIGHT;
			if (f == 1 && side == 2 && Math.abs(z) == 2) return Mat.CANDLES;
			if (f > 3 && side + Math.abs(z) == 1 && noise(f * 0.6 + x * 9 + z * 5, 1.5, 74) < 0.45) return Mat.LIGHT;
			// At its end, tall and thin, what they thought was worth a kingdom.
			if (z == HALL_SOUTH && side % 3 == 0 && side < 8 && f <= 12 - side) return f == 12 - side ? Mat.SIGN : f % 4 == 3 ? Mat.VEIN : f % 2 == 0 ? Mat.STONE : Mat.BRICK;
			return f == 0 && side == 5 && z % 3 == 0 && hash(x, z, 75) < 0.6 ? Mat.CLOTH : Mat.AIR;
		}
		if (z >= ENTRY_NORTH && z < DOOR && side == ENTRY - 1 && (z == -19 || z == -13) && f == 0) return Mat.CANDLES;
		if (z >= ENTRY_NORTH && z < DOOR && side == ENTRY && (z == -19 || z == -13) && f <= 5) return f == 5 ? Mat.SIGN : Mat.STONE;
		if (side < SIDE_IN || z < SIDE_NORTH) return Mat.AIR;
		if (x < 0) { // three of theirs, who stayed
			boolean tomb = side >= 13 && side <= 16 && Math.floorMod(z, 3) != 0 && z > SIDE_NORTH && z < SIDE_SOUTH;
			return tomb && f == 0 ? Mat.STONE : tomb && f == 1 && side < 16 && !(z < -18 && side < 15) ? Mat.SLAB : side == 17 && f == 0 && Math.floorMod(z, 3) == 1 ? Mat.CANDLES : Mat.AIR;
		}
		if (f == 0 && side == SIDE_OUT - 1 && (z == SIDE_NORTH + 1 || z == SIDE_SOUTH - 1)) return Mat.CANDLES;
		// The nine worlds once more, one stone for each: theirs is the one in the middle.
		if (side == 14 && z >= SIDE_NORTH + 1 && z <= SIDE_SOUTH - 1) {
			int which = z + 17, tall = 3 - Math.abs(which);
			return f < Math.max(1, tall) ? Mat.BRICK : f == Math.max(1, tall) ? which == 0 ? Mat.VEIN : Mat.SIGN : Mat.AIR;
		}
		return Mat.AIR;
	}

	/** Where the chests stand: x, y, z. */
	static List<int[]> chests() {
		return List.of(new int[] {-SIDE_IN - 1, FLOOR, SIDE_NORTH + 1}, new int[] {SIDE_OUT - 1, FLOOR, -17});
	}

	/** The light over the Aether, down there: it goes out when it is taken. x, y, z. */
	static List<int[]> lights() {
		List<int[]> all = new ArrayList<>();
		for (int y = ALTAR + 1; y < GROUND; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (at(x, y, z) == Mat.LIGHT) all.add(new int[] {x, y, z});
		return all;
	}

	// ------------------------------------------------------------------ the stones that move

	/** One block of a stone, from {@link #HEART}, and which stone it is part of. */
	record Stone(int x, int y, int z, Mat mat, int group) {
	}

	/** What it tore off, and never let go of: around it like a ring that is not finished. */
	static List<Stone> adrift() {
		List<Stone> all = new ArrayList<>();
		for (int i = 0; i < 16 && all.size() < 150; i++) {
			double way = i * 2.4 + 0.7, far = 17 + 7 * hash(i, 1, 76), high = 13 + i * 3.1;
			int x0 = (int) Math.round(Math.sin(way) * far), y0 = (int) Math.round(high), z0 = (int) Math.round(Math.cos(way) * far);
			if (!room(x0, y0, z0)) continue;
			// Splinters of a wall, each on its own slant.
			double size = 2.2 + 1.3 * hash(i, 2, 76), turn = Math.PI * hash(i, 3, 76), tilt = 0.35 + 0.6 * hash(i, 4, 76);
			for (int x = -4; x <= 4; x++) for (int y = -4; y <= 4; y++) for (int z = -4; z <= 4; z++) {
				double a = x * Math.cos(turn) + z * Math.sin(turn), thin = z * Math.cos(turn) - x * Math.sin(turn), up = y * Math.cos(tilt) + a * Math.sin(tilt), along = a * Math.cos(tilt) - y * Math.sin(tilt);
				if (Math.abs(up) / size + Math.abs(along) / (size * 0.75) >= 1 || Math.abs(thin) >= 0.62) continue;
				double roll = hash(x * 31 + y + i * 99, z, 77);
				all.add(new Stone(x0 + x, GROUND + y0 + y - HEART, z0 + z, roll < 0.18 ? Mat.VEIN : roll < 0.65 ? Mat.STONE : Mat.RAW, i));
			}
		}
		return all;
	}

	/** Whether nothing is there already, nor just above and below where it goes. */
	private static boolean room(int x0, int y0, int z0) {
		for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
			SvartalfPlan.Column column = SvartalfPlan.column(x0 + x, z0 + z);
			for (int y = -6; y <= 6; y++) if (column.at(GROUND + y0 + y) != Mat.AIR) return false;
		}
		return true;
	}
}
