package com.mcumod.phases.phase3.knowhere;

import static com.mcumod.phases.phase3.space.AsteroidPlan.hash;
import static com.mcumod.phases.phase3.space.AsteroidPlan.noise;

import java.util.List;

/**
 * Knowhere: the severed head of a being as old as the stars, adrift in space, and the free port dug into it. Ships come in through its eyes, which look
 * south. The same in every world; pure, so that it can be walked through by tests.
 */
public final class KnowherePlan {

	/** What a block is made of; the generator gives each its block. The colour is for views without the game and from far away. */
	public enum Mat {
		AIR(0x0A0A12), BONE(0x8F8071), WORN(0x6B5D55), MARROW(0xF0A83C), DECK(0x3C3F46), PAVING(0x57504C), LINE(0xE8C24A), LAMP(0xFFD88A), NEON(0xE070D8), COOL(0x66D8E8),
		RUST(0x9A5A3C), PATINA(0x4F8F7C), SHEET(0x6E737C), CLAY(0x6A4634), GLASS(0x3A5A66), POST(0x4A3A2C), COUNTER(0x7A5A38), RED(0xB03A30), BLUE(0x3A62B0), GREEN(0x4C8C3A),
		PURPLE(0x8040A8), BARREL(0x6E5030), CHAIN(0x30343C), LANTERN(0xFFC870), BOARD(0xC8A870), CASE(0xA8D0D8), TABLE(0x6A4A30), SAPLING(0x4F9A3A);

		public final int colour;

		Mat(int colour) {
			this.colour = colour;
		}
	}

	/** Who lives by the market, and where they stand. */
	public enum Place {
		MECHANIC(-10, -2, -90), GUNSMITH(10, -2, 90), VICTUALLER(-10, -16, -90), ANTIQUARY(10, -16, 90), BARKEEP(0, -48, 0);

		public final int x, z;
		/** Which way they look: towards the street. */
		public final float yaw;

		Place(int x, int z, float yaw) {
			this.x = x;
			this.z = z;
			this.yaw = yaw;
		}
	}

	/** Middle of the head. */
	public static final int MIDDLE = 128;
	/** First free block above the streets. */
	public static final int GROUND = 112;
	/** Middle of the square where ships come down. */
	public static final int LAND_Z = 24, SQUARE = 15;
	/** Middle of an eye, as it opens on space. */
	public static final int EYE_X = 21, EYE_Y = 124, EYE_Z = 66;
	/** Where bounties are posted: on the front of the tavern. */
	public static final int BOARD_X = -5, BOARD_Z = -33;
	public static final int LOWEST = 40, HIGHEST = 200;
	private static final int TAVERN_FRONT = -34, TAVERN_BACK = -51, TAVERN_SIDE = 12, TAVERN_HIGH = 7;

	private KnowherePlan() {
	}

	/** Where those who look for a captain sit, in the tavern: as many as there are kinds of them. */
	public static List<int[]> crew() {
		return List.of(new int[]{7, -37}, new int[]{-7, -37}, new int[]{10, -40}, new int[]{-10, -40});
	}

	/** Where passers-by are at home: along the street, on the square, in the tavern. */
	public static List<int[]> passers() {
		return List.of(new int[]{3, 2}, new int[]{-3, -9}, new int[]{4, -22}, new int[]{-4, -28}, new int[]{-12, 16}, new int[]{13, 20}, new int[]{3, -40}, new int[]{-7, -44});
	}

	/** Nothing at all in that column. */
	public static boolean isVoid(int x, int z) {
		return Math.abs(x) > 66 || z < -86 || z > 84;
	}

	public static Mat at(int x, int y, int z) {
		if (y < LOWEST || y > HIGHEST || isVoid(x, z)) return Mat.AIR;
		double hollow = hollow(x, y, z);
		if (hollow < 1 && y >= GROUND) return city(x, y, z);
		if (y == GROUND - 1 && hollow < 1) return floor(x, z);
		Mat bone = shell(x, y, z);
		if (bone == Mat.AIR || y <= GROUND + 5 || hollow > 1.045) return bone;
		// Those who dug their homes into the wall of the cave.
		int cell = Math.floorDiv(z, 5), row = Math.floorDiv(y, 4), side = x < 0 ? 0 : 1;
		boolean pane = Math.floorMod(z, 5) >= 1 && Math.floorMod(z, 5) <= 2 && Math.floorMod(y, 4) >= 1 && Math.floorMod(y, 4) <= 2;
		double who = hash(cell, row, side, 61);
		return pane && who < 0.4 && Math.abs(x) > 12 ? who < 0.05 ? Mat.NEON : who < 0.1 ? Mat.COOL : Mat.LAMP : bone;
	}

	/** The head alone, without the city: what is seen from space. */
	public static Mat shell(int x, int y, int z) {
		double dy = y - MIDDLE, ax = Math.abs(x);
		if (isVoid(x, z)) return Mat.AIR;
		double lumps = (noise(x / 9.0, y / 9.0, z / 9.0, 51) - 0.5) * 0.07 + (noise(x / 3.5, y / 3.5, z / 3.5, 52) - 0.5) * 0.03;
		double head = Math.min(ball(x, dy - 14, z + 10, 59, 52, 70), ball(x, dy + 20, z - 34, 41, 42, 42));
		head = Math.min(head, ball(x, dy + 56, z - 38, 29, 19, 32));              // the jaw
		head = Math.min(head, ball(ax - 31, dy + 21, z - 48, 14, 8, 20));         // cheekbones
		head = Math.min(head, ball(ax - 19, dy - 10, z - 50, 20, 8, 14));         // the brow
		head += lumps;
		if (head > 1) return Mat.AIR;
		double eye = eye(ax, dy, z);
		if (eye < 1) return Mat.AIR;
		if (ball(ax - 64, dy + 8, z - 26, 13, 20, 24) + lumps < 1) return Mat.AIR;  // temples
		double nose = (dy + 36) / 17;                                               // wide below, pointed above
		if (z > 54 && nose > 0 && nose < 1 && ax < 8 * (1 - nose) + 0.5 && ax > (nose < 0.35 ? 0.9 : -1)) return Mat.AIR;
		if (dy > -49 && dy < -40 && z > 40 + ax * ax / 40) {                        // teeth, some of them gone
			int tooth = Math.floorDiv(x + 2, 5);
			boolean gap = Math.floorMod(x + 2, 5) == 0 || hash(tooth, dy > -44.5 ? 1 : 0, 0, 53) < 0.18 || dy == -44;
			if (gap) return Mat.AIR;
		}
		if (ball(x, dy + 54, z + 36, 18, 25, 20) + lumps < 1) return Mat.AIR;      // where the neck was
		if (dy > 24 && Math.hypot(x - 20, z + 22) < 9 + 5 * (noise(x / 4.0, y / 5.0, z / 4.0, 54) - 0.5)) return Mat.AIR; // broken through the crown
		double crack = Math.abs(noise(x / 13.0, y / 13.0, z / 13.0, 55) - 0.5);
		if (eye < 1.12 || z > 50 && ax < 11 && nose > -0.1 && nose < 1.1 && z < 58) return Mat.WORN;
		if (crack < 0.007) return Mat.MARROW;
		return crack < 0.05 || noise(x / 6.0, y / 6.0, z / 6.0, 56) > 0.66 ? Mat.WORN : Mat.BONE;
	}

	/** At the bottom of an eye, where the lights of the city are seen from space. */
	public static boolean isEye(double x, double y, double z) {
		return eye(Math.abs(x), y - MIDDLE, z) < 1.08;
	}

	private static double eye(double ax, double dy, double z) {
		return ball(ax - EYE_X, dy - (EYE_Y - MIDDLE), z - EYE_Z, 15, 12, 44);
	}

	/** Less than 1 inside. */
	private static double ball(double x, double y, double z, double rx, double ry, double rz) {
		x /= rx;
		y /= ry;
		z /= rz;
		return Math.sqrt(x * x + y * y + z * z);
	}

	/** The cave behind the eyes. */
	private static double hollow(int x, int y, int z) {
		return ball(x, y - MIDDLE - 4, z + 10, 48, 40, 58);
	}

	/** How far the outside is from the middle, that way; the eyes are seen into. */
	public static double surface(double wx, double wy, double wz) {
		double far = 132;
		while (far > 12 && shell((int) Math.floor(wx * far), (int) Math.floor(MIDDLE + wy * far), (int) Math.floor(wz * far)) == Mat.AIR) far -= 0.5;
		return far;
	}

	private static Mat floor(int x, int z) {
		double r = Math.hypot(x, z - LAND_Z);
		if (r <= SQUARE + 1) {
			if (r > SQUARE) return Math.floorMod(x + z, 5) == 0 ? Mat.LAMP : Mat.RUST;
			if (r > 10 && r <= 11 || Math.abs(x) < 1 && r > 4 && r < 9) return Mat.LINE;
			return Mat.DECK;
		}
		if (Math.abs(x) <= 5 && z < LAND_Z) return Math.abs(x) == 5 ? Mat.SHEET : hash(x, 0, z, 62) < 0.2 ? Mat.SHEET : Mat.PAVING;
		return hash(x, 0, z, 63) < 0.3 ? Mat.DECK : Mat.PAVING;
	}

	private static Mat city(int x, int y, int z) {
		int up = y - GROUND, ax = Math.abs(x);
		if (eye(ax, y - MIDDLE, z) < 1 || Math.hypot(x, z - LAND_Z) <= SQUARE) return Mat.AIR;
		if (z <= TAVERN_FRONT + 1 && z >= TAVERN_BACK && ax <= TAVERN_SIDE) return tavern(x, up, z);
		if (ax >= 7 && ax <= 14) {
			if (z >= -5 && z <= 1) return stall(x, ax, up, z + 2, x < 0 ? Mat.RED : Mat.BLUE, x < 0 ? 0 : 1);
			if (z >= -19 && z <= -13) return stall(x, ax, up, z + 16, x < 0 ? Mat.GREEN : Mat.PURPLE, x < 0 ? 2 : 3);
		}
		Mat strung = strung(ax, up, z);
		if (strung != Mat.AIR) return strung;
		if (ax == 6 && up <= 3 && z < 6 && z > TAVERN_FRONT + 4 && z != -3 && z != -17 && Math.floorMod(z, 7) == 4) return up == 3 ? Mat.LAMP : Mat.POST;
		return ax >= 17 && z <= 6 ? house(x, ax, up, z) : Mat.AIR;
	}

	/** Lanterns hung across the street. */
	private static Mat strung(int ax, int up, int z) {
		if (ax > 17 || z > 4 || z < TAVERN_FRONT + 3 || Math.floorMod(z, 7) != 2) return Mat.AIR;
		int sag = 8 + ax * ax / 72;
		if (up == sag) return Mat.CHAIN;
		return up == sag - 1 && ax % 4 == 2 ? Mat.LANTERN : Mat.AIR;
	}

	/** Open towards the street: a counter, a roof of cloth, the goods behind. @param dz from its middle */
	private static Mat stall(int x, int ax, int up, int dz, Mat cloth, int trade) {
		int side = Math.abs(dz);
		if (up > 4) return Mat.AIR;
		if (up == 4) return Math.floorMod(dz, 2) == 0 ? cloth : ax < 8 ? Mat.AIR : trade == 3 ? Mat.LINE : Mat.SHEET;
		if (side == 3 && (ax == 7 || ax == 14)) return Mat.POST;
		if (up == 3 && ax == 11 && side == 2) return Mat.LAMP;
		if (ax == 14) return up == 2 && side < 2 ? Mat.LAMP : Mat.RUST;
		if (ax == 8 && up == 0) return side < 3 ? Mat.COUNTER : Mat.AIR;
		if (ax != 13) return Mat.AIR;
		return switch (trade) {
			case 0 -> up == 0 ? side == 1 ? Mat.PATINA : Mat.SHEET : up == 1 && side == 2 ? Mat.CHAIN : Mat.AIR;
			case 1 -> up == 0 ? Mat.SHEET : up == 1 && side != 1 ? Mat.BARREL : Mat.AIR;
			case 2 -> up == 0 || up == 1 && side > 0 ? Mat.BARREL : Mat.AIR;
			default -> up == 0 ? Mat.SHEET : up == 1 ? Mat.CASE : Mat.AIR;
		};
	}

	private static Mat tavern(int x, int up, int z) {
		int ax = Math.abs(x);
		if (z == TAVERN_FRONT + 1) { // what is fixed on its front
			if (x == BOARD_X && up == 1) return Mat.BOARD;
			return Mat.AIR;
		}
		if (up > TAVERN_HIGH) return up == TAVERN_HIGH + 1 && (z == TAVERN_FRONT || z == TAVERN_BACK || ax == TAVERN_SIDE) ? Mat.RUST : Mat.AIR;
		if (up == TAVERN_HIGH) return Mat.SHEET;
		boolean front = z == TAVERN_FRONT, wall = front || z == TAVERN_BACK || ax == TAVERN_SIDE;
		if (wall) {
			if (front && ax <= 1 && up <= 2) return Mat.AIR;
			if (front && up == 4 && ax <= 4) return Mat.NEON;
			if ((ax == TAVERN_SIDE) && front) return Mat.POST;
			if (up >= 1 && up <= 2 && (front ? ax >= 7 && ax <= 9 : Math.floorMod(z, 5) < 2)) return Mat.GLASS;
			return up == 0 || up == 3 ? Mat.RUST : Mat.CLAY;
		}
		if (up == TAVERN_HIGH - 1 && ax % 5 == 0 && Math.floorMod(z, 5) == 2) return Mat.LAMP;
		if (z == -46 && ax <= 6 && up == 0) return Mat.COUNTER;
		if (z == -46 && x == 4 && up == 1) return Mat.SAPLING;
		if (z == TAVERN_BACK + 1 && ax <= 8) return up == 0 || up == 2 ? Mat.BARREL : up == 1 && ax % 4 == 0 ? Mat.COOL : Mat.AIR;
		return up == 0 && (ax == 5 || ax == 9) && (z == -38 || z == -42) ? Mat.TABLE : Mat.AIR;
	}

	/** Homes piled upon each other, of whatever ships have left. */
	private static Mat house(int x, int ax, int up, int z) {
		int px = Math.floorDiv(ax - 17, 9), pz = Math.floorDiv(z + 66, 9), side = x < 0 ? 0 : 1, in = Math.floorMod(ax - 17, 9), along = Math.floorMod(z + 66, 9);
		if (in == 8 || along == 8) return Mat.AIR;
		int plot = px * 2 + side, floors = 2 + (int) (4 * hash(plot, 0, pz, 64)) + px, storey = up / 5, row = up % 5;
		if (storey >= floors) return up == floors * 5 && (in == 0 || in == 7 || along == 0 || along == 7) ? Mat.SHEET : Mat.AIR;
		int back = hash(plot, storey, pz, 65) < 0.35 && storey > 0 ? 1 : 0;
		if (in < back) return row == 0 && storey > 0 ? Mat.DECK : Mat.AIR;
		boolean wall = in == back || in == 7 || along == 0 || along == 7;
		if (row == 4) return Mat.SHEET;
		if (!wall) return Mat.AIR;
		if (storey == 0 && in == back && along == 3 && row < 2) return Mat.AIR;
		double skin = hash(plot, storey, pz, 66);
		Mat made = skin < 0.3 ? Mat.RUST : skin < 0.52 ? Mat.PATINA : skin < 0.76 ? Mat.CLAY : Mat.SHEET;
		if (row == 3 && in == back && hash(plot, storey, pz, 67) < 0.22 && along > 1 && along < 6) return hash(plot, storey, pz, 68) < 0.5 ? Mat.NEON : Mat.COOL;
		boolean pane = row >= 1 && row <= 2 && (in == back ? along == 1 || along == 2 || along == 5 || along == 6 : in == 3 || in == 4);
		return pane ? hash(plot * 7 + along / 4, storey, pz, 69) < 0.55 ? Mat.LAMP : Mat.GLASS : made;
	}
}
