package com.mcumod.phases.phase3.morag;

import static com.mcumod.phases.phase3.vormir.VormirPlan.hash;
import static com.mcumod.phases.phase3.vormir.VormirPlan.noise;

import com.mcumod.phases.phase3.morag.MoragLand.Mat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The temple of the Orb, drawn once: the vault of {@code MoragPlan}, larger, and cut in a cliff that the sea covers up to the middle. No
 * game class here.
 * <p>
 * From the island of the ships: steps down into the basin, the causeway, the front and its gate, the corridor of slabs with a crypt to the
 * east and a cistern to the west. All of that is under the sea when it is high. Up the great stair, never under water: the hall, the room
 * of the stone the light obeys, the camp of the looters, the field of light, the Orb. The way out goes east from the hall, through a light
 * that only opens from inside, and comes back along the shore.
 */
public final class DrownedTemple {

	/** What the generator puts there once the blocks are in place. */
	public enum Kind {
		CRYPT_LOOT, LOOTER_LOOT, LOG, SIGN, ORLONI
	}

	public record Thing(int x, int y, int z, Kind kind) {
	}

	/** Nothing of it is higher. */
	static final int TOP = 84;
	private static final int WEST = -36, EAST = 40, NORTH = -88, SOUTH = 68, BOTTOM = 46;
	/** Feet: in the corridor, and in what stays dry. */
	static final int LOW = Tide.LOW, DRY = Tide.HIGH + 1;
	/** Ends of the corridor, of the stair and of the hall, going north; then the field, and the middle of the room of the Orb. */
	private static final int CORRIDOR = -29, STAIR = CORRIDOR - 13, HALL = STAIR - 17, FIELD = HALL - 1, ORB_Z = FIELD - 13, ROUND = 10;
	/** Where the Orb waits. */
	public static final int[] ORB = {0, DRY + 1, ORB_Z};
	/** The two stones that put out the field, from the hall and from inside, and the one of the way out. */
	static final int[] PLATE = {14, DRY, -52}, INNER_PLATE = {2, DRY, FIELD - 3}, OUT_PLATE = {18, DRY, -45};
	/** The light of the way out. */
	private static final int OUT = 23;

	private static final int WIDE = EAST - WEST + 1, LONG = SOUTH - NORTH + 1;
	private final byte[] grid = new byte[WIDE * LONG * (TOP - BOTTOM + 1)];
	private final List<Thing> things = new ArrayList<>();
	private static final Mat[] MATS = Mat.values();

	private static final class Drawn {
		static final DrownedTemple ONE = new DrownedTemple();
	}

	private DrownedTemple() {
		stairs();
		causeway();
		front();
		corridor();
		crypt();
		cistern();
		greatStair();
		hall();
		stoneRoom();
		camp();
		chamber();
		wayOut();
	}

	static boolean covers(int x, int z) {
		return x >= WEST && x <= EAST && z >= NORTH && z <= SOUTH;
	}

	/** Null where the temple says nothing. */
	static Mat at(int x, int y, int z) {
		if (!covers(x, z) || y < BOTTOM || y > TOP) return null;
		int mat = Drawn.ONE.grid[index(x, y, z)];
		return mat == 0 ? null : MATS[mat - 1];
	}

	public static List<Thing> things() {
		return Drawn.ONE.things;
	}

	private static int index(int x, int y, int z) {
		return ((z - NORTH) * WIDE + x - WEST) * (TOP - BOTTOM + 1) + y - BOTTOM;
	}

	// ------------------------------------------------------------------ the brush

	private void put(int x, int y, int z, Mat mat) {
		if (covers(x, z) && y >= BOTTOM && y <= TOP) grid[index(x, y, z)] = (byte) (mat.ordinal() + 1);
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Mat mat) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) put(x, y, z, mat);
	}

	private Mat now(int x, int y, int z) {
		int mat = covers(x, z) && y >= BOTTOM && y <= TOP ? grid[index(x, y, z)] : 0;
		return mat == 0 ? null : MATS[mat - 1];
	}

	private static Mat brick(int x, int y, int z) {
		double worn = hash(x * 57 + y, z, 200);
		return worn < 0.13 ? Mat.PRISMARINE : worn < 0.17 ? Mat.CRACKED : Mat.BRICK;
	}

	private static Mat tile(int x, int z) {
		return Math.floorMod(x + z, 4) == 0 ? Mat.DARK : brick(x, 3, z);
	}

	/** Digs that, and lines with bricks whatever is around it and not dug yet. */
	private void room(int x0, int y0, int z0, int x1, int y1, int z1) {
		for (int x = x0 - 2; x <= x1 + 2; x++) for (int y = y0 - 2; y <= y1 + 2; y++) for (int z = z0 - 2; z <= z1 + 2; z++) {
			if (x >= x0 && x <= x1 && y >= y0 && y <= y1 && z >= z0 && z <= z1) put(x, y, z, Mat.AIR);
			else if (now(x, y, z) == null) put(x, y, z, y == y0 - 1 ? tile(x, z) : brick(x, y, z));
		}
	}

	/** A stone of the wall with its light on. */
	private void rune(int x, int y, int z) {
		put(x, y, z, Mat.RUNE);
	}

	private void thing(int x, int y, int z, Kind kind) {
		things.add(new Thing(x, y, z, kind));
	}

	// ------------------------------------------------------------------ the basin

	/** From the island down to the bottom, between two walls. */
	private void stairs() {
		for (int z = LOW + 1; z <= 66; z++) {
			int step = z - 1;
			for (int x = -5; x <= 5; x++) {
				boolean wall = Math.abs(x) == 5;
				for (int y = BOTTOM; y < step; y++) put(x, y, z, brick(x, y, z));
				if (wall) {
					int over = z % 4 == 0 ? step + 2 : step + 1;
					for (int y = step; y <= over; y++) put(x, y, z, y == over ? Mat.DARK : brick(x, y, z));
					if (z % 8 == 0) rune(x, step + 1, z);
				} else put(x, step, z, Mat.STEP_S);
				for (int y = wall ? step + 3 : step + 1; y <= step + 12; y++) put(x, y, z, Mat.AIR);
			}
		}
	}

	/** Slabs from the steps to the gate, an arch over them, columns on both sides; not all of them stand. */
	private void causeway() {
		for (int z = MoragLand.FACE + 1; z <= LOW; z++) for (int x = -3; x <= 3; x++) {
			boolean edge = Math.abs(x) == 3;
			if (edge && hash(x, z, 201) < 0.4) continue;
			for (int y = BOTTOM; y < LOW; y++) put(x, y, z, y == LOW - 1 ? edge ? Mat.DARK : tile(x, z) : brick(x, y, z));
			for (int y = LOW; y < LOW + 5; y++) put(x, y, z, Mat.AIR);
		}
		// The arch: what one sees of it above the high sea says where the temple is.
		for (int x = -7; x <= 7; x++) for (int y = LOW; y <= LOW + 21; y++) for (int z = 38; z <= 39; z++) {
			double r = Math.hypot(x, y < LOW + 13 ? 0 : y - LOW - 13), side = Math.abs(x);
			if (r > 7.3 || r < 4.6 || x > 2 && y > LOW + 15 + 3 * hash(x, y, 202)) continue;
			put(x, y, z, side > 6 || r > 6.5 ? Mat.DARK : brick(x, y, z));
			if (side == 5 && y % 4 == 1 && y < LOW + 14 || y == LOW + 18 && x == 0) rune(x, y, z);
		}
		for (int side = -1; side <= 1; side += 2) fill(side * 4, BOTTOM, 37, side * 7, LOW, 40, Mat.DARK);
		for (int z : new int[]{4, 13, 22, 31, 46}) for (int side = -1; side <= 1; side += 2) {
			double chance = hash(z, side, 203);
			column(side < 0 ? -10 : 8, z, chance < 0.25 ? 3 + (int) (chance * 20) : chance < 0.65 ? 11 + (int) (chance * 9) : 22, side);
		}
		// Something big that the sea has left there.
		for (int i = 0; i < 15; i++) {
			int z = 12 + i, x = -19 + (int) Math.round(Math.sin(i * 0.35) * 1.4), y = LOW - 1;
			fill(x, BOTTOM + 2, z, x, y, z, Mat.BONE_Z);
			if (i % 3 != 0) continue;
			int tall = 5 - Math.abs(i - 6) / 3;
			for (int way = -1; way <= 1; way += 2) {
				put(x + way, y, z, Mat.BONE_X);
				put(x + way * 2, y, z, Mat.BONE_X);
				for (int up = 1; up <= tall; up++) put(x + way * 3, y + up, z, Mat.BONE_Y);
				put(x + way * 2, y + tall + 1, z, Mat.BONE_X);
			}
		}
		// Blocks that fell from the front.
		for (int i = 0; i < 16; i++) {
			int x = 12 + (int) (12 * hash(i, 1, 204)), z = 2 + (int) (20 * hash(i, 2, 204)), tall = 1 + (int) (4 * hash(i, 3, 204));
			for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) for (int y = BOTTOM; y < LOW - 1 + tall - dx * dz; y++) put(x + dx, y, z + dz, hash(x + dx, y, 205) < 0.3 ? Mat.DARK : brick(x + dx, y, z + dz));
		}
	}

	private void column(int x, int z, int tall, int side) {
		for (int dx = 0; dx <= 2; dx++) for (int dz = 0; dz <= 2; dz++) {
			boolean corner = dx != 1 && dz != 1;
			int until = tall >= 22 ? tall : tall + (int) (3.4 * hash(x + dx, z + dz, 206));
			for (int y = BOTTOM; y < LOW + until; y++) {
				int up = y - LOW;
				boolean band = up <= 0 || up == 10 || up >= 20;
				if (corner && !band) continue;
				put(x + dx, y, z + dz, band ? Mat.DARK : brick(x + dx, y, z + dz));
			}
		}
		if (tall >= 22) for (int dx = -1; dx <= 3; dx++) for (int dz = -1; dz <= 3; dz++) put(x + dx, LOW + 22, z + dz, Mat.DARK);
		if (tall > 6) rune(x + 1 - side, LOW + 5, z + 1);
		// The rest of it, where it fell.
		if (tall < 9) for (int i = 0; i < 6; i++) for (int dz = 0; dz <= 1; dz++) for (int up = 0; up <= 1; up++) put(x + 1 + side * (4 + i), LOW - 1 + up, z + dz, i == 5 ? Mat.DARK : brick(i, up, dz));
	}

	private void front() {
		int face = MoragLand.FACE + 1;
		for (int x = -15; x <= 15; x++) for (int y = BOTTOM; y <= LOW + 22; y++) put(x, y, MoragLand.FACE, Math.abs(x) == 15 || y == LOW + 9 || y == LOW + 20 ? Mat.DARK : brick(x, y, 0));
		// Four columns, what they carry, and the pediment.
		for (int side = -1; side <= 1; side += 2) for (int from : new int[]{5, 11}) for (int dx = 0; dx <= 2; dx++) for (int dz = 1; dz <= 3; dz++) for (int y = BOTTOM; y <= LOW + 18; y++) {
			boolean band = y <= LOW + 1 || y == LOW + 10 || y >= LOW + 17;
			if (dx != 1 && dz != 2 && !band) continue;
			put(side * (from + dx), y, face - 1 + dz, band ? Mat.DARK : brick(from + dx, y, dz));
		}
		for (int y = LOW + 19; y <= LOW + 30; y++) {
			int half = y <= LOW + 21 ? 15 : 15 - (y - LOW - 21) * 2 + 1;
			for (int x = -half; x <= half; x++) for (int z = face; z <= face + 2; z++) {
				boolean edge = y == LOW + 19 || y == LOW + 21 || y > LOW + 21 && Math.abs(x) >= half - 1;
				if (y > LOW + 21 && z == face + 2 && !edge) continue;
				// The east end of it is gone.
				if (x > 8 && y > LOW + 20 - (x - 8) * 0.5 + 3 * hash(x, y, 207)) continue;
				put(x, y, z, edge ? Mat.DARK : brick(x, y, z));
			}
		}
		for (int x = -2; x <= 2; x++) for (int y = LOW + 23; y <= LOW + 27; y++) {
			double r = Math.hypot(x, y - LOW - 25);
			if (r < 2.4) put(x, y, face + 1, r < 0.5 ? Mat.LANTERN : r < 1.6 ? Mat.DARK : Mat.RUNE);
		}
		// The gate.
		for (int x = -3; x <= 3; x++) for (int y = LOW; y <= LOW + 8; y++) for (int z = MoragLand.FACE - 2; z <= face; z++) if (y < LOW + 6 || Math.hypot(x, y - LOW - 5) < 3.7) put(x, y, z, Mat.AIR);
		for (int side = -1; side <= 1; side += 2) for (int y = LOW + 1; y <= LOW + 7; y += 2) rune(side * 4, y, MoragLand.FACE);
	}

	// ------------------------------------------------------------------ under the sea

	private void corridor() {
		room(-3, LOW, CORRIDOR, 3, LOW + 8, MoragLand.FACE - 3);
		for (int z = CORRIDOR; z <= MoragLand.FACE - 3; z++) {
			boolean rib = Math.floorMod(z, 5) == 1;
			for (int side = -1; side <= 1; side += 2) {
				put(side * 3, LOW + 8, z, brick(3, 8, z));
				if (rib) {
					for (int y = LOW; y <= LOW + 7; y++) put(side * 3, y, z, Mat.DARK);
					put(side * 2, LOW + 8, z, side < 0 ? Mat.OVER_W : Mat.OVER_E);
					rune(side * 4, LOW + 3, z);
				}
			}
			if (rib) put(0, LOW + 9, z, Mat.LANTERN);
			// Slabs that sank a little under those who ran.
			for (int x = -2; x <= 2; x++) if (hash(x, z, 208) < 0.2) put(x, LOW - 1, z, Mat.CRACKED);
		}
		// One of the pilasters lies across the way.
		for (int i = 0; i < 4; i++) put(-2 + i, LOW, -13, i == 3 ? Mat.SLAB : Mat.DARK);
	}

	private void crypt() {
		room(7, LOW, -23, 16, LOW + 5, -13);
		fill(3, LOW, -19, 6, LOW + 3, -17, Mat.AIR);
		for (int y = LOW; y <= LOW + 3; y++) for (int z : new int[]{-20, -16}) put(5, y, z, Mat.DARK);
		for (int x : new int[]{9, 13}) for (int z : new int[]{-22, -15}) {
			fill(x, LOW, z, x + 1, LOW, z + 1, Mat.DARK);
			for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) if (hash(x + dx, z + dz, 209) < 0.7) put(x + dx, LOW + 1, z + dz, Mat.SLAB);
		}
		put(16, LOW, -18, Mat.BARREL);
		thing(16, LOW, -18, Kind.CRYPT_LOOT);
		put(15, LOW, -20, Mat.BONE_X);
		put(14, LOW, -20, Mat.BONE_X);
		put(8, LOW, -13, Mat.BONE_Y);
		put(16, LOW, -23, Mat.BONE_Y);
		put(12, LOW + 6, -18, Mat.LANTERN);
		for (int z = -21; z <= -15; z += 3) rune(17, LOW + 2, z);
	}

	/** It fell in long ago. Along its western wall one still climbs to the camp. */
	private void cistern() {
		room(-16, LOW, -26, -7, LOW + 6, -12);
		fill(-6, LOW, -19, -3, LOW + 3, -17, Mat.AIR);
		for (int y = LOW; y <= LOW + 3; y++) for (int z : new int[]{-20, -16}) put(-5, y, z, Mat.DARK);
		// The stair, and room for one's head above it.
		for (int z = -13; z >= -25; z--) {
			int step = LOW + -13 - z;
			for (int x = -16; x <= -15; x++) {
				for (int y = LOW; y < step; y++) put(x, y, z, brick(x, y, z));
				put(x, step, z, Mat.STEP_N);
				for (int y = step + 1; y <= step + 4; y++) put(x, y, z, Mat.AIR);
			}
		}
		for (int z = -27; z <= -11; z++) for (int x = -18; x <= -13; x++) for (int y = LOW + 7; y <= DRY + 5; y++) if (now(x, y, z) == null) put(x, y, z, brick(x, y, z));
		for (int i = 0; i < 26; i++) {
			int x = -13 + (int) (6 * hash(i, 1, 210)), z = -26 + (int) (14 * hash(i, 2, 210));
			if (z >= -20 && z <= -16) continue;
			for (int y = LOW; y < LOW + 1 + (int) (4 * hash(i, 3, 210) * hash(i, 4, 210)); y++) put(x, y, z, hash(i, y, 211) < 0.4 ? Mat.TUFF : brick(x, y, z));
		}
		put(-11, LOW + 7, -18, Mat.LANTERN);
		for (int z = -24; z <= -14; z += 5) rune(-17, LOW + 14, z);
		room(-16, DRY, -43, -15, DRY + 3, -26);
		put(-15, DRY + 4, -35, Mat.LANTERN);
	}

	// ------------------------------------------------------------------ above the sea

	private void greatStair() {
		for (int z = CORRIDOR - 1; z >= STAIR; z--) {
			int step = LOW + CORRIDOR - 1 - z;
			for (int x = -5; x <= 5; x++) for (int y = step - 2; y <= step + 11; y++) {
				boolean open = Math.abs(x) <= 3 && y > step && y <= step + 8;
				if (open) put(x, y, z, Mat.AIR);
				else if (now(x, y, z) == null || Math.abs(x) <= 3) put(x, y, z, y == step ? Math.abs(x) <= 3 ? Mat.STEP_N : Mat.DARK : brick(x, y, z));
			}
			if (Math.floorMod(z, 4) == 0) for (int side = -1; side <= 1; side += 2) rune(side * 4, step + 2, z);
		}
		put(0, LOW + 15, -35, Mat.LANTERN);
	}

	private void hall() {
		room(-8, DRY, HALL, 8, DRY + 10, STAIR - 1);
		for (int z = HALL; z < STAIR; z++) for (int x = -8; x <= 8; x++) {
			// A vault, lower at the sides.
			double over = Math.hypot(x / 8.6, 1) ; // how far from the middle
			int until = DRY + 10 - (int) Math.max(0, Math.round((over - 1) * 11 + (Math.abs(x) > 6 ? 1 : 0)));
			for (int y = until + 1; y <= DRY + 10; y++) put(x, y, z, Math.floorMod(z, 4) == 2 ? Mat.DARK : brick(x, y, z));
			if (Math.abs(x) == 2) put(x, DRY - 1, z, Mat.DARK);
		}
		for (int z : new int[]{-45, -50, -55}) for (int side = -1; side <= 1; side += 2) {
			boolean broken = z == -50 && side > 0;
			for (int y = DRY; y <= DRY + 9; y++) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
				if (broken && y > DRY + 2 + 2 * hash(dx, dz, 212)) continue;
				put(side * (5 + dx), y, z + dz, y == DRY || y == DRY + 8 ? Mat.DARK : brick(dx, y, dz));
			}
			if (!broken) rune(side * 5, DRY + 4, z);
		}
		// Its other end.
		for (int i = 0; i < 3; i++) put(7, DRY, -49 + i, i == 2 ? Mat.DARK : brick(i, 0, 0));
		for (int z : new int[]{-46, -52, -57}) put(0, DRY + 11, z, Mat.LANTERN);
		for (int z : new int[]{-49, -55}) {
			put(0, DRY + 10, z, Mat.CHAIN);
			put(0, DRY + 9, z, Mat.CHAIN);
			put(0, DRY + 8, z, Mat.SOUL_HANGING);
		}
		// Those who ran at the light.
		put(-3, DRY, HALL + 1, Mat.SKULL);
		put(-4, DRY, HALL + 1, Mat.BONE_X);
		put(4, DRY, HALL + 2, Mat.SKULL);
		put(5, DRY, HALL + 1, Mat.BONE_Z);
		put(-7, DRY, HALL, Mat.WEB);
		put(8, DRY, HALL, Mat.POT);
		put(-8, DRY, STAIR - 1, Mat.POT);
		put(3, DRY + 2, HALL, Mat.SIGN);
		thing(3, DRY + 2, HALL, Kind.SIGN);
		// The field, and the signs its light runs through.
		for (int x = -4; x <= 4; x++) for (int y = DRY - 1; y <= DRY + 7; y++) for (int z = FIELD - 1; z <= FIELD; z++) put(x, y, z, Math.abs(x) > 2 || y > DRY + 4 || y < DRY ? Mat.DARK : Mat.AIR);
		for (int x = -2; x <= 2; x++) {
			for (int y = DRY; y <= DRY + 4; y++) put(x, y, FIELD, Mat.FIELD_X);
			rune(x, DRY - 1, FIELD);
		}
		for (int z = FIELD; z <= PLATE[2]; z++) rune(2, DRY - 1, z);
		for (int x = 2; x <= PLATE[0]; x++) rune(x, DRY - 1, PLATE[2]);
		for (int z = FIELD; z >= INNER_PLATE[2]; z--) rune(2, DRY - 1, z);
		for (int[] at : new int[][]{{-6, -47}, {4, -53}, {-2, -57}}) thing(at[0], DRY, at[1], Kind.ORLONI);
	}

	/** To the east, the stone the light obeys. */
	private void stoneRoom() {
		room(12, DRY, -56, 18, DRY + 4, -49);
		fill(9, DRY, -53, 11, DRY + 2, -51, Mat.AIR);
		for (int x = 9; x <= 11; x++) for (int z = -53; z <= -51; z++) put(x, DRY - 1, z, z == PLATE[2] ? Mat.RUNE : tile(x, z));
		put(PLATE[0], DRY, PLATE[2], Mat.PLATE);
		for (int[] at : new int[][]{{13, -53}, {15, -53}, {13, -51}, {15, -51}}) put(at[0], DRY - 1, at[1], Mat.DARK);
		for (int x : new int[]{12, 18}) for (int z : new int[]{-56, -49}) fill(x, DRY, z, x, DRY + 4, z, Mat.DARK);
		put(15, DRY + 5, -52, Mat.LANTERN);
		rune(19, DRY + 1, -52);
		put(17, DRY, -56, Mat.POT);
		put(16, DRY, -56, Mat.WEB);
	}

	/** To the west, those who came before. */
	private void camp() {
		room(-18, DRY, -57, -11, DRY + 3, -46);
		fill(-16, DRY, -45, -15, DRY + 2, -44, Mat.AIR);
		fill(-10, DRY, -51, -9, DRY + 2, -50, Mat.AIR);
		put(-14, DRY, -51, Mat.CAMPFIRE);
		put(-18, DRY, -56, Mat.RUG);
		put(-17, DRY, -56, Mat.RUG);
		put(-18, DRY, -53, Mat.RUG);
		put(-17, DRY, -53, Mat.RUG);
		put(-18, DRY, -54, Mat.SKULL);
		put(-12, DRY, -57, Mat.BARREL);
		thing(-12, DRY, -57, Kind.LOOTER_LOOT);
		put(-14, DRY, -57, Mat.LECTERN);
		thing(-14, DRY, -57, Kind.LOG);
		put(-18, DRY, -46, Mat.POT);
		put(-11, DRY, -46, Mat.SOUL_LANTERN);
		put(-15, DRY + 4, -52, Mat.LANTERN);
		thing(-13, DRY, -48, Kind.ORLONI);
	}

	private void chamber() {
		for (int z = ORB_Z - ROUND - 2; z <= FIELD - 2; z++) for (int x = -ROUND - 2; x <= ROUND + 2; x++) {
			double away = Math.hypot(x, z - ORB_Z);
			for (int y = DRY - 3; y <= DRY + 17; y++) {
				double round = y < DRY + 6 ? ROUND + 0.4 : Math.sqrt(Math.max(0, 1 - Math.pow((y - DRY - 5) / 9.6, 2))) * (ROUND + 0.4);
				if (y >= DRY && away <= round) put(x, y, z, Mat.AIR);
				else if (away <= round + 2.2 || y > DRY + 13 && away < 3) {
					double turn = Math.toDegrees(Math.atan2(z - ORB_Z, x));
					boolean rib = y >= DRY && Math.abs(turn - Math.round(turn / 30) * 30) * away * Math.PI / 180 < 0.8 && away <= round + 1;
					// A moat all around, lit from below; one crosses it from the door.
					boolean moat = away > 7 && away <= ROUND + 0.4 && Math.abs(x) > 1, dry = y == DRY - 1;
					Mat floor = Math.abs(away - 5.5) < 0.5 ? Mat.RUNE : away < 3.4 || away > 6.4 && away < 7.6 ? Mat.DARK : tile(x, z);
					put(x, y, z, y < DRY ? moat ? dry ? Mat.POOL : Math.floorMod((int) Math.round(turn / 15), 3) == 0 ? Mat.LANTERN : Mat.PRISMARINE : dry ? floor : brick(x, y, z)
							: rib || y == DRY + 6 ? Mat.DARK : brick(x, y, z));
				}
			}
		}
		// The door goes through the wall.
		for (int x = -4; x <= 4; x++) for (int z = FIELD - 4; z <= FIELD - 1; z++) for (int y = DRY - 1; y <= DRY + 6; y++) {
			boolean inside = Math.hypot(x, z - ORB_Z) <= ROUND + 0.4;
			if (y >= DRY && y <= DRY + 4 && Math.abs(x) <= 2) put(x, y, z, Mat.AIR);
			else if (!inside && y >= DRY) put(x, y, z, Mat.DARK);
			else if (y < DRY && Math.abs(x) <= 2) put(x, y, z, x == 2 ? Mat.RUNE : tile(x, z));
		}
		for (int z = FIELD - 1; z >= INNER_PLATE[2]; z--) rune(2, DRY - 1, z);
		put(INNER_PLATE[0], DRY, INNER_PLATE[2], Mat.PLATE);
		// Water comes down from four mouths into the moat.
		for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
			int x = sx * 6, z = ORB_Z + sz * 7;
			for (int y = DRY; y <= DRY + 5; y++) put(x, y, z, Mat.FALL);
			put(x, DRY + 6, z, Mat.POOL);
			for (int[] by : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) put(x + by[0], DRY + 6, z + by[1], Mat.DARK);
			put(x, DRY + 7, z, Mat.DARK);
			rune(x - sx, DRY + 6, z);
		}
		// The Orb.
		for (int x = -2; x <= 2; x++) for (int dz = -2; dz <= 2; dz++) {
			boolean corner = Math.abs(x) == 2 && Math.abs(dz) == 2;
			if (!corner) put(x, DRY, ORB_Z + dz, dz == 2 ? Mat.STEP_N : dz == -2 ? Mat.STEP_S : x == 2 ? Mat.STEP_W : x == -2 ? Mat.STEP_E : x == 0 && dz == 0 ? Mat.LANTERN : Mat.DARK);
		}
		put(ORB[0], ORB[1], ORB[2], Mat.STAND);
		for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
			int x = sx * 4, z = ORB_Z + sz * 4;
			fill(x, DRY, z, x, DRY + 3, z, brick(sx, 1, sz));
			rune(x, DRY + 4, z);
			put(x, DRY, z, Mat.DARK);
			put(x, DRY + 5, z, Mat.SLAB);
		}
		fill(0, DRY + 11, ORB_Z, 0, DRY + 14, ORB_Z, Mat.CHAIN);
		put(0, DRY + 10, ORB_Z, Mat.SOUL_HANGING);
		for (int[] at : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) put(at[0], DRY + 15, ORB_Z + at[1], Mat.LANTERN);
	}

	/** East, then along the shore: nobody has to wait for the sea. */
	private void wayOut() {
		int z = OUT_PLATE[2];
		room(12, DRY, z - 1, 37, DRY + 2, z + 1);
		fill(9, DRY, z - 1, 11, DRY + 2, z + 1, Mat.AIR);
		for (int x = 9; x <= 11; x++) for (int side = -1; side <= 1; side++) put(x, DRY - 1, z + side, tile(x, z + side));
		put(OUT_PLATE[0], DRY, z, Mat.PLATE);
		for (int x = OUT_PLATE[0]; x <= OUT; x++) rune(x, DRY - 1, z);
		for (int side = -1; side <= 1; side++) {
			for (int y = DRY; y <= DRY + 2; y++) put(OUT, y, z + side, Mat.FIELD_Z);
			rune(OUT, DRY - 1, z + side);
			// One step up, to the shore.
			put(28, DRY, z + side, Mat.STEP_E);
			for (int x = 29; x <= EAST; x++) {
				put(x, DRY, z + side, tile(x, z + side));
				put(x, DRY + 3, z + side, Mat.AIR);
				if (x > 37) fill(x, DRY + 1, z + side, x, DRY + 3, z + side, Mat.AIR);
				else put(x, DRY + 4, z + side, brick(x, 4, z + side));
			}
			put(28, DRY + 3, z + side, Mat.AIR);
			put(28, DRY + 4, z + side, Mat.DARK);
		}
		for (int x : new int[]{15, 26, 33}) put(x, DRY + (x < 28 ? 3 : 4), z, Mat.LANTERN);
		// Its door outside.
		for (int side = -2; side <= 2; side += 4) for (int y = DRY; y <= DRY + 4; y++) put(37, y, z + side, Mat.DARK);
	}

	// ------------------------------------------------------------------ the water the tide moves

	/** @param open the sea is there when it is high; otherwise it is rock, right beside: water only gets there if somebody has dug */
	public record Cell(int x, int z, boolean open) {
	}

	private static final class Basin {
		static final List<List<Cell>> LAYERS = fill();
	}

	/** Every place of that layer the tide goes to, the furthest from the gate first. */
	public static List<Cell> layer(int y) {
		return Basin.LAYERS.get(y - Tide.LOW);
	}

	private static final int AROUND = 40;

	/** From the causeway, through whatever is not closed, between the low and the high sea. */
	private static List<List<Cell>> fill() {
		int wide = AROUND * 2 + 1, length = SOUTH - NORTH + 1;
		MoragLand.Column[] columns = new MoragLand.Column[wide * length];
		boolean[] seen = new boolean[wide * length * Tide.LAYERS];
		ArrayDeque<int[]> next = new ArrayDeque<>();
		next.add(new int[]{0, Tide.LOW, 10});
		while (!next.isEmpty()) {
			int[] at = next.poll();
			int x = at[0], y = at[1], z = at[2];
			if (y < Tide.LOW || y >= Tide.HIGH) continue;
			if (Math.abs(x) > AROUND || z < NORTH || z > SOUTH) throw new IllegalStateException("the basin is open at " + x + " " + y + " " + z);
			int column = (z - NORTH) * wide + x + AROUND, cell = column * Tide.LAYERS + y - Tide.LOW;
			if (seen[cell]) continue;
			if (columns[column] == null) columns[column] = MoragLand.column(x, z);
			if (!columns[column].wet(y)) continue;
			seen[cell] = true;
			for (int[] way : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) next.add(new int[]{x + way[0], y + way[1], z + way[2]});
		}
		List<List<Cell>> layers = new ArrayList<>();
		for (int up = 0; up < Tide.LAYERS; up++) {
			List<Cell> cells = new ArrayList<>();
			for (int z = 1; z < length - 1; z++) for (int x = 1; x < wide - 1; x++) {
				int column = z * wide + x;
				boolean open = seen[column * Tide.LAYERS + up];
				boolean beside = seen[(column - 1) * Tide.LAYERS + up] || seen[(column + 1) * Tide.LAYERS + up] || seen[(column - wide) * Tide.LAYERS + up] || seen[(column + wide) * Tide.LAYERS + up];
				if (open || beside) cells.add(new Cell(x - AROUND, z + NORTH, open));
			}
			cells.sort(Comparator.comparingDouble((Cell c) -> -Math.hypot(c.x, c.z - MoragLand.FACE) - 3 * noise(c.x / 5.0, c.z / 5.0, 213)));
			layers.add(List.copyOf(cells));
		}
		return layers;
	}
}
