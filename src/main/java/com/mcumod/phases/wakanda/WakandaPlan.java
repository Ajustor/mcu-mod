package com.mcumod.phases.wakanda;

import java.util.ArrayList;
import java.util.List;

/**
 * The drawing of the city, the same in every world: blocks around its middle, x to the east, z to the south, y above the ground of the
 * plaza (0 is what one walks on). Pure, so that tests can walk through it.
 *
 * <p>From the gate, in the south, the great avenue leads to the plaza and its panther, then up to the palace. To the east the market
 * and its stream; to the north-east the falls and the circle of the challenge; to the west the laboratory with what feeds the dome; to the
 * north-west the garden of the herb; to the south-west the way down to the mine. A promenade goes around it all.
 */
public final class WakandaPlan {

	/** What the city is made of. The order means nothing: it is never saved. */
	public enum Mat {
		/** Whatever was there. */
		KEEP, AIR, GRASS, DIRT, ROCK,
		CLAY, CLAY_DARK, CARVED, METAL, METAL_LIT, PAVING, PAVING_LIT, THATCH, WINDOW, GLASS, LAMP, WOOD,
		STAIR_NORTH, STAIR_SOUTH, STAIR_EAST, STAIR_WEST, LADDER_NORTH,
		WATER, FALLS, REEDS, TRUNK, LEAVES, HERB, HERB_SOIL, FLOWER, FLOWER_RED,
		VIBRANIUM, ORE_ROCK, CRYSTAL, CARPET, THRONE, BENCH, GENERATOR, STALL, AWNING, AWNING_PALE, CHEST_SOUTH, CHEST_EAST, POT, SCREEN;

		public boolean solid() {
			return switch (this) {
				case KEEP, AIR, WATER, FALLS, REEDS, HERB, FLOWER, FLOWER_RED, CARPET, LADDER_NORTH -> false;
				default -> true;
			};
		}

		/** Where one may stand with one's body. */
		public boolean open() {
			return switch (this) {
				case AIR, REEDS, HERB, FLOWER, FLOWER_RED, CARPET, LADDER_NORTH -> true;
				default -> false;
			};
		}

		boolean wet() {
			return this == WATER || this == FALLS;
		}
	}

	/** Half of the city, on the ground: what is hidden from outside. */
	public static final int CORE = 56;
	/** How far the land around is reshaped to meet it. */
	public static final int RIM = 80;
	public static final int LOWEST = -26, HIGHEST = 50;
	private static final int REACH = 60, WIDE = REACH * 2 + 1, TALL = HIGHEST - LOWEST + 1;

	/** The dome: how far its middle is under the ground, and its radius. */
	public static final int SUNK = 16, RADIUS = 76;

	/** A place of the city people go to, on foot. */
	public enum Place {
		GATE(0, 1, 53), PLAZA(6, 1, 8), PALACE(0, 5, -34), MARKET(33, 1, 3), LABORATORY(-34, 1, 4), GARDEN(-31, 1, -25), ARENA(30, 1, -22), MINE(-33, -17, 26);

		public final int x, y, z;

		Place(int x, int y, int z) {
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	/** Who lives there. */
	public enum Who {
		TCHALLA, SHURI, MBAKU, SPEAR, SHIELD, CITIZEN, TRADER
	}

	/** @param radius how far they walk from there, 0 to stay put; @param yaw where they look */
	public record Post(Who who, int x, int y, int z, int radius, float yaw) {
	}

	/** From the seat of the king to those who stroll. */
	public static final List<Post> POSTS = List.of(
			new Post(Who.TCHALLA, 0, 7, -41, 0, 0),
			new Post(Who.SHURI, -40, 1, 2, 3, -90),
			new Post(Who.MBAKU, 31, 1, -29, 0, 45),
			new Post(Who.SHIELD, -3, 1, 52, 0, 0), new Post(Who.SHIELD, 3, 1, 52, 0, 0),
			new Post(Who.SPEAR, -4, 5, -23, 0, 0), new Post(Who.SPEAR, 4, 5, -23, 0, 0),
			new Post(Who.SHIELD, -4, 5, -38, 0, 0), new Post(Who.SHIELD, 4, 5, -38, 0, 0),
			new Post(Who.SPEAR, -26, 1, 3, 0, -90), new Post(Who.SHIELD, -6, 1, 28, 0, -45),
			new Post(Who.SPEAR, -33, -17, 22, 3, 45), new Post(Who.SHIELD, -24, 1, -18, 0, -45),
			new Post(Who.SPEAR, 20, 1, -15, 0, 0),
			new Post(Who.SPEAR, 2, 1, 38, 14, 0), new Post(Who.SPEAR, 12, 1, 8, 14, 0), new Post(Who.SPEAR, 24, 1, 2, 14, 0),
			new Post(Who.CITIZEN, 8, 1, 10, 12, 0), new Post(Who.CITIZEN, -8, 1, 10, 12, 0), new Post(Who.CITIZEN, 30, 1, 0, 9, 0),
			new Post(Who.CITIZEN, 34, 1, 3, 9, 0), new Post(Who.CITIZEN, -20, 1, 0, 12, 0), new Post(Who.CITIZEN, 3, 1, 32, 14, 0), new Post(Who.CITIZEN, 25, 1, -14, 6, 0),
			new Post(Who.TRADER, 28, 1, -7, 3, 0), new Post(Who.TRADER, 38, 1, -7, 3, 0), new Post(Who.TRADER, 28, 1, 8, 3, 180), new Post(Who.TRADER, 38, 1, 8, 3, 180));

	/** What feeds the dome, on its stand in the laboratory. */
	public static final int[] GENERATOR = {-36, 2, 0};
	/** The circle of the challenge: its middle, and how far one may go from it. */
	public static final int[] ARENA = {30, 1, -24};
	public static final int ARENA_RADIUS = 7;
	/** Chests of the treasury and of the laboratory. */
	public static final List<int[]> TREASURE = List.of(new int[] {-9, 5, -42}, new int[] {9, 5, -42});
	public static final int[] STORES = {-42, 1, -4};

	private static byte[] drawn;

	private final byte[] blocks = new byte[WIDE * WIDE * TALL];

	private WakandaPlan() {
	}

	/** What is there. Outside of the drawing, KEEP. */
	public static Mat at(int x, int y, int z) {
		if (Math.abs(x) > REACH || Math.abs(z) > REACH || y < LOWEST || y > HIGHEST) return Mat.KEEP;
		return MATS[plan()[index(x, y, z)]];
	}

	private static final Mat[] MATS = Mat.values();

	private static synchronized byte[] plan() {
		if (drawn == null) {
			WakandaPlan plan = new WakandaPlan();
			plan.draw();
			drawn = plan.blocks;
		}
		return drawn;
	}

	private static int index(int x, int y, int z) {
		return ((x + REACH) * WIDE + z + REACH) * TALL + y - LOWEST;
	}

	/** Height of the land there once the city stands: level under it, back to what it was at the rim. */
	public static int land(double fromMiddle, int natural, int ground) {
		if (fromMiddle <= CORE + 1) return ground;
		if (fromMiddle >= RIM) return natural;
		double t = (fromMiddle - CORE - 1) / (RIM - CORE - 1), s = t * t * (3 - 2 * t);
		return (int) Math.round(ground + (natural - ground) * s);
	}

	// ------------------------------------------------------------------------------------------------ tools

	private void set(int x, int y, int z, Mat mat) {
		if (Math.abs(x) <= REACH && Math.abs(z) <= REACH && y >= LOWEST && y <= HIGHEST) blocks[index(x, y, z)] = (byte) mat.ordinal();
	}

	private Mat get(int x, int y, int z) {
		return Math.abs(x) <= REACH && Math.abs(z) <= REACH && y >= LOWEST && y <= HIGHEST ? MATS[blocks[index(x, y, z)]] : Mat.KEEP;
	}

	private void box(int x0, int y0, int z0, int x1, int y1, int z1, Mat mat) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) set(x, y, z, mat);
		}
	}

	private interface Brush {
		void at(int x, int z, double far, double angle);
	}

	/** Everything in a circle. Half radii make rounder circles. */
	private static void disc(int cx, int cz, double radius, Brush brush) {
		int r = (int) Math.ceil(radius);
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
			double far = Math.sqrt(x * x + z * z);
			if (far <= radius) brush.at(cx + x, cz + z, far, Math.atan2(z, x));
		}
	}

	private void round(int cx, int cz, double radius, int y0, int y1, Mat mat) {
		disc(cx, cz, radius, (x, z, far, angle) -> box(x, y0, z, x, y1, z, mat));
	}

	private void ring(int cx, int cz, double radius, double inner, int y0, int y1, Mat mat) {
		disc(cx, cz, radius, (x, z, far, angle) -> {
			if (far > inner) box(x, y0, z, x, y1, z, mat);
		});
	}

	/** A way on the ground. Goes over water as a bridge does. */
	private void way(double x0, double z0, double x1, double z1, double half) {
		double length = Math.hypot(x1 - x0, z1 - z0);
		for (int x = (int) (Math.min(x0, x1) - half - 1); x <= Math.max(x0, x1) + half + 1; x++) for (int z = (int) (Math.min(z0, z1) - half - 1); z <= Math.max(z0, z1) + half + 1; z++) {
			double t = Math.clamp(((x - x0) * (x1 - x0) + (z - z0) * (z1 - z0)) / (length * length), 0, 1), far = Math.hypot(x - x0 - t * (x1 - x0), z - z0 - t * (z1 - z0));
			if (far > half) continue;
			if (Math.hypot(x, z) > CORE - 0.5) continue;
			boolean bridge = get(x, 0, z).wet() || get(x, -1, z).wet();
			set(x, 0, z, bridge && far > half - 1 ? Mat.METAL_LIT : Mat.PAVING);
		}
	}

	/** Lamps under a roof, hung once every roof is there. */
	private final List<int[]> hanging = new ArrayList<>();

	private void hang() {
		for (int[] lamp : hanging) {
			set(lamp[0], lamp[1], lamp[2], Mat.LAMP);
			for (int y = lamp[1] + 1; !get(lamp[0], y, lamp[2]).solid() && y < lamp[1] + 8; y++) set(lamp[0], y, lamp[2], Mat.METAL);
		}
	}

	private void lamp(int x, int z) {
		if (get(x, 1, z) != Mat.AIR || get(x, 0, z).wet()) return;
		box(x, 1, z, x, 2, z, Mat.METAL);
		set(x, 3, z, Mat.LAMP);
	}

	private void planted(int x, int z, int height) {
		if (get(x, 0, z) != Mat.GRASS || get(x, 1, z) != Mat.AIR) return;
		box(x, 1, z, x, height, z, Mat.TRUNK);
		disc(x, z, 2.6, (a, b, far, angle) -> {
			if (get(a, height, b) == Mat.AIR) set(a, height, b, Mat.LEAVES);
			if (far < 1.6 && get(a, height + 1, b) == Mat.AIR) set(a, height + 1, b, Mat.LEAVES);
		});
	}

	// ------------------------------------------------------------------------------------------------ the city

	private void draw() {
		disc(0, 0, CORE + 0.5, (x, z, far, angle) -> {
			box(x, 1, z, x, HIGHEST, z, Mat.AIR);
			set(x, 0, z, Mat.GRASS);
			box(x, -3, z, x, -1, z, Mat.DIRT);
			box(x, -6, z, x, -4, z, Mat.ROCK);
		});
		falls();
		ways();
		plaza();
		gate();
		palace();
		laboratory();
		market();
		arena();
		garden();
		mine();
		quarters();
		greenery();
		hang();
	}

	private void ways() {
		disc(0, 0, 51.5, (x, z, far, angle) -> {
			if (far > 48.5 && !(x > 26 && z < -22)) {
				boolean bridge = get(x, 0, z).wet();
				set(x, 0, z, bridge && (far > 50.5 || far < 49.5) ? Mat.METAL_LIT : Mat.PAVING);
			}
		});
		way(0, 14, 0, 55, 3.4);
		way(14, 0, 49, 0, 2.4);
		way(-14, 0, -27, 0, 2.4);
		way(0, -14, 0, -21, 6.4);
		way(10, -10, 22, -18, 1.9);
		way(-10, -10, -24, -20, 1.9);
		way(-3, 26, -10, 26, 1.9);
		way(-48, 12, -36, 8, 1.6);
		// Threads of light along the great avenue.
		for (int z = 16; z < 54; z++) if (z % 6 < 4) {
			set(-3, 0, z, Mat.PAVING_LIT);
			set(3, 0, z, Mat.PAVING_LIT);
		}
	}

	private void plaza() {
		disc(0, 0, 14.5, (x, z, far, angle) -> {
			double sector = Math.abs(((angle / Math.PI * 4 + 8) % 1) - 0.5);
			boolean lit = far > 11.6 && far < 12.6 || far > 6 && far < 11.6 && sector < 0.32 / Math.max(1, far * 0.35);
			set(x, 0, z, lit ? Mat.PAVING_LIT : far > 13.2 ? Mat.CLAY_DARK : Mat.PAVING);
		});
		// The panther, sitting, looking down the avenue.
		round(0, 0, 4.6, 1, 1, Mat.CLAY_DARK);
		ring(0, 0, 4.6, 3.6, 1, 1, Mat.METAL_LIT);
		round(0, 0, 3.6, 2, 2, Mat.CARVED);
		box(-1, 3, -3, 1, 5, -1, Mat.METAL); // haunches
		box(-2, 3, -2, 2, 4, 0, Mat.METAL);
		box(-1, 4, -1, 1, 7, 1, Mat.METAL); // chest
		box(-1, 3, 1, -1, 5, 2, Mat.METAL); // forelegs
		box(1, 3, 1, 1, 5, 2, Mat.METAL);
		box(0, 3, 1, 0, 5, 1, Mat.METAL);
		box(-1, 8, 0, 1, 10, 2, Mat.METAL); // head
		box(-1, 8, 3, 1, 8, 3, Mat.METAL);
		set(-1, 9, 3, Mat.METAL_LIT);
		set(1, 9, 3, Mat.METAL_LIT);
		set(0, 9, 3, Mat.METAL);
		set(-1, 11, 0, Mat.METAL);
		set(1, 11, 0, Mat.METAL);
		box(2, 3, -3, 3, 3, -2, Mat.METAL); // tail
		set(3, 3, -1, Mat.METAL);
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI / 8 + i * Math.PI / 4;
			lamp((int) Math.round(Math.cos(angle) * 14), (int) Math.round(Math.sin(angle) * 14));
		}
	}

	/** Two blades of dark metal, leaning towards each other. */
	private void gate() {
		for (int side = -1; side <= 1; side += 2) {
			for (int y = 1; y <= 15; y++) {
				int in = y / 5, wide = y < 9 ? 2 : 1;
				box(side * (6 - in), y, 48, side * (6 - in + wide), y, 50, y == 6 || y == 12 ? Mat.CARVED : Mat.METAL);
				set(side * (6 - in), y, 50, y % 5 == 0 ? Mat.METAL : Mat.METAL_LIT);
				set(side * (6 - in), y, 48, y % 5 == 0 ? Mat.METAL : Mat.METAL_LIT);
			}
			box(side * 5, 1, 47, side * 9, 1, 51, Mat.CLAY_DARK);
			for (int z = 18; z <= 46; z += 7) lamp(side * 5, z);
		}
		box(-3, 0, 47, 3, 0, 51, Mat.PAVING);
	}

	private void palace() {
		// A stand of three steps, the stairs in front.
		box(-17, 1, -46, 17, 2, -23, Mat.CLAY);
		box(-17, 3, -46, 17, 3, -23, Mat.CARVED);
		box(-16, 4, -45, 16, 4, -24, Mat.PAVING);
		box(-16, 4, -23, 16, 4, -22, Mat.PAVING);
		box(-17, 1, -22, 17, 3, -22, Mat.CLAY);
		for (int i = 0; i < 4; i++) {
			box(-6, 1, -21 + i, 6, 3 - i, -21 + i, Mat.CLAY);
			box(-6, 4 - i, -21 + i, 6, 4 - i, -21 + i, Mat.STAIR_NORTH);
			box(-8, 1, -21 + i, -7, 5 - i, -21 + i, Mat.CLAY_DARK);
			box(7, 1, -21 + i, 8, 5 - i, -21 + i, Mat.CLAY_DARK);
		}
		set(-8, 3, -18, Mat.LAMP);
		set(8, 3, -18, Mat.LAMP);
		// The hall.
		int back = -44, front = -26;
		box(-11, 5, back, 11, 15, front, Mat.CLAY);
		box(-10, 5, back + 1, 10, 14, front - 1, Mat.AIR);
		box(-11, 9, back, 11, 9, front, Mat.CARVED);
		box(-10, 9, back + 1, 10, 9, front - 1, Mat.AIR);
		// Roofs that step back, each with its line of light.
		box(-12, 15, back - 1, 12, 15, front + 1, Mat.CLAY_DARK);
		box(-9, 16, back + 2, 9, 18, front - 2, Mat.CLAY);
		ledge(-9, 9, back + 2, front - 2, 17);
		box(-10, 19, back + 1, 10, 19, front - 1, Mat.CLAY_DARK);
		box(-6, 20, back + 5, 6, 23, front - 5, Mat.CLAY);
		ledge(-6, 6, back + 5, front - 5, 21);
		box(-7, 24, back + 4, 7, 24, front - 4, Mat.CLAY_DARK);
		box(-3, 25, -37, 3, 27, -33, Mat.METAL);
		box(-2, 28, -36, 2, 29, -34, Mat.METAL_LIT);
		box(-1, 30, -36, 1, 32, -34, Mat.METAL);
		box(0, 33, -35, 0, 38, -35, Mat.METAL_LIT);
		// Tall windows on the sides, columns within.
		for (int z = back + 3; z <= front - 3; z += 4) for (int side = -1; side <= 1; side += 2) {
			box(side * 11, 6, z, side * 11, 8, z + 1, Mat.WINDOW);
			box(side * 11, 10, z, side * 11, 13, z + 1, Mat.WINDOW);
		}
		for (int z = -41; z <= -29; z += 4) for (int side = -1; side <= 1; side += 2) {
			box(side * 6, 5, z, side * 6, 14, z, Mat.METAL);
			set(side * 6, 7, z, Mat.METAL_LIT);
			set(side * 6, 11, z, Mat.METAL_LIT);
			set(side * 6, 14, z, Mat.CARVED);
			set(side * 6, 9, z, Mat.LAMP);
		}
		for (int z = -40; z <= -28; z += 4) set(0, 14, z, Mat.LAMP);
		// The door, under the face of the panther.
		box(-2, 5, front, 2, 8, front, Mat.AIR);
		box(-3, 5, front + 1, -3, 9, front + 1, Mat.METAL);
		box(3, 5, front + 1, 3, 9, front + 1, Mat.METAL);
		box(-3, 9, front + 1, 3, 9, front + 1, Mat.METAL_LIT);
		String[] face = {
				"#.......#",
				"##.....##",
				"#########",
				"#########",
				"#o##.##o#",
				"##oo.oo##",
				".#######.",
				"..##o##..",
				"...###..."};
		for (int row = 0; row < face.length; row++) for (int i = 0; i < 9; i++) {
			char c = face[row].charAt(i);
			if (c != '.') set(i - 4, 19 - row, front + 1, c == 'o' ? Mat.METAL_LIT : Mat.METAL);
		}
		box(-4, 15, front, 4, 18, front, Mat.CLAY_DARK);
		// Carpet up to the throne.
		box(-1, 5, -38, 1, 5, front, Mat.CARPET);
		box(-5, 5, -43, 5, 5, -40, Mat.CLAY_DARK);
		box(-3, 6, -43, 3, 6, -41, Mat.CARVED);
		box(-5, 5, -39, 5, 5, -39, Mat.STAIR_NORTH);
		box(-3, 6, -40, 3, 6, -40, Mat.STAIR_NORTH);
		box(-1, 7, -42, 1, 7, -42, Mat.METAL);
		set(0, 7, -42, Mat.THRONE);
		box(-1, 7, -43, 1, 11, -43, Mat.METAL);
		box(-2, 7, -43, -2, 9, -43, Mat.METAL_LIT);
		box(2, 7, -43, 2, 9, -43, Mat.METAL_LIT);
		set(-1, 12, -43, Mat.METAL);
		set(1, 12, -43, Mat.METAL);
		set(0, 10, -43, Mat.METAL_LIT);
		for (int side = -1; side <= 1; side += 2) set(side * 5, 6, -43, Mat.LAMP);
		// The council sits on both sides.
		for (int z = -36; z <= -30; z += 2) for (int side = -1; side <= 1; side += 2) set(side * 9, 5, z, side < 0 ? Mat.STAIR_WEST : Mat.STAIR_EAST);
		for (int[] chest : TREASURE) set(chest[0], chest[1], chest[2], Mat.CHEST_SOUTH);
		set(-10, 5, -42, Mat.POT);
		set(10, 5, -42, Mat.POT);
		// Two towers, and the bridge between them.
		spire(-14, -35, 4.6, 43);
		spire(14, -35, 4.6, 39);
		box(-11, 29, -36, -8, 29, -34, Mat.METAL);
		for (int x = -10; x <= 10; x++) {
			for (int z = -36; z <= -34; z++) if (get(x, 29, z) == Mat.AIR) set(x, 29, z, Mat.METAL);
			if (get(x, 28, -35) == Mat.AIR) set(x, 28, -35, Mat.METAL_LIT);
			for (int z = -36; z <= -34; z += 2) if (get(x, 30, z) == Mat.AIR) set(x, 30, z, Mat.GLASS);
		}
		for (int side = -1; side <= 1; side += 2) for (int x = 9; x <= 15; x += 3) set(side * x, 5, -23, Mat.LAMP);
	}

	private void ledge(int x0, int x1, int z0, int z1, int y) {
		for (int x = x0 + 1; x < x1; x++) if ((x - x0) % 3 != 0) {
			set(x, y, z0, Mat.WINDOW);
			set(x, y, z1, Mat.WINDOW);
		}
		for (int z = z0 + 1; z < z1; z++) if ((z - z0) % 3 != 0) {
			set(x0, y, z, Mat.WINDOW);
			set(x1, y, z, Mat.WINDOW);
		}
	}

	/** A slender tower: it narrows as it climbs, belted with light, a crown of rings on top. Not to be climbed. */
	private void spire(int cx, int cz, double radius, int top) {
		for (int y = 1; y <= top; y++) {
			double t = (double) y / top, r = radius * (1 - 0.55 * t * t);
			int up = y;
			disc(cx, cz, r, (x, z, far, angle) -> {
				boolean shell = far > r - 1.2, strip = Math.abs(Math.sin(angle * 2)) < 0.30;
				set(x, up, z, !shell ? Mat.CLAY_DARK : up % 9 == 0 ? Mat.CARVED : strip && up > 5 && up % 9 != 1 ? up % 2 == 0 ? Mat.WINDOW : Mat.METAL : Mat.CLAY);
			});
			if (y == top * 2 / 3 || y == top - 3) ring(cx, cz, r + 2.2, 0, y, y, Mat.METAL);
			if (y == top * 2 / 3 - 1 || y == top - 4) ring(cx, cz, r + 1.2, r - 0.6, y, y, Mat.METAL_LIT);
		}
		for (int i = 1; i <= 4; i++) set(cx, top + i, cz, i == 4 ? Mat.LAMP : Mat.METAL);
	}

	/** A round house of glass and metal: what feeds the dome is in the middle of it, for all to see. */
	private void laboratory() {
		int cx = -36, cz = 0;
		round(cx, cz, 10.5, 0, 0, Mat.CLAY_DARK);
		round(cx, cz, 9.5, 0, 0, Mat.PAVING);
		disc(cx, cz, 9.5, (x, z, far, angle) -> {
			if (far > 8.4) for (int y = 1; y <= 6; y++) {
				boolean rib = Math.abs(((angle / Math.PI * 6 + 12) % 1) - 0.5) > 0.36;
				set(x, y, z, y == 1 ? Mat.CLAY_DARK : y == 6 ? Mat.CARVED : rib ? Mat.METAL : Mat.GLASS);
			}
			// Its roof, a flat vault with ribs of light.
			int vault = 6 + (int) Math.round(Math.sqrt(Math.max(0, 9.5 * 9.5 - far * far)) * 0.52);
			boolean rib = far < 1.8 || Math.abs(((angle / Math.PI * 4 + 8) % 1) - 0.5) > 0.5 - 0.42 / Math.max(1, far * 0.8);
			int from = 6 + (int) Math.round(Math.sqrt(Math.max(0, 9.5 * 9.5 - (far + 1) * (far + 1))) * 0.52);
			if (far <= 8.4) for (int y = Math.max(7, Math.min(from + 1, vault)); y <= vault; y++) set(x, y, z, rib ? y % 3 == 0 ? Mat.METAL_LIT : Mat.METAL : Mat.GLASS);
			else if (vault > 6) box(x, 7, z, x, vault, z, Mat.METAL);
		});
		box(cx, 11, cz, cx, 12, cz, Mat.METAL_LIT);
		box(cx, 13, cz, cx, 15, cz, Mat.METAL);
		set(cx, 16, cz, Mat.LAMP);
		// Doors, towards the plaza and towards the promenade.
		box(cx + 8, 1, cz - 1, cx + 10, 3, cz + 1, Mat.AIR);
		box(cx + 9, 4, cz - 2, cx + 9, 4, cz + 2, Mat.METAL_LIT);
		box(cx - 1, 1, cz + 8, cx + 1, 3, cz + 10, Mat.AIR);
		box(cx - 2, 4, cz + 9, cx + 2, 4, cz + 9, Mat.METAL_LIT);
		// The generator, and what comes out of it.
		ring(cx, cz, 3.5, 2.4, 0, 0, Mat.PAVING_LIT);
		round(cx, cz, 1.5, 1, 1, Mat.METAL);
		set(GENERATOR[0], GENERATOR[1], GENERATOR[2], Mat.GENERATOR);
		for (int i = 0; i < 4; i++) {
			int dx = i < 2 ? -5 : 5, dz = i % 2 == 0 ? -5 : 5;
			box(cx + dx, 1, cz + dz, cx + dx, 5, cz + dz, Mat.METAL);
			set(cx + dx, 3, cz + dz, Mat.METAL_LIT);
			set(cx + dx, 6, cz + dz, Mat.LAMP);
		}
		// Shuri's corner.
		set(cx - 6, 1, cz + 3, Mat.BENCH);
		set(cx - 6, 1, cz + 4, Mat.METAL);
		set(cx - 7, 1, cz - 2, Mat.METAL);
		set(cx - 7, 1, cz - 1, Mat.METAL);
		set(cx - 7, 2, cz - 1, Mat.SCREEN);
		set(cx - 7, 2, cz - 2, Mat.SCREEN);
		set(cx - 5, 1, cz + 5, Mat.METAL);
		set(STORES[0], STORES[1], STORES[2], Mat.CHEST_EAST);
		set(cx + 3, 1, cz - 7, Mat.METAL);
		set(cx + 4, 1, cz - 7, Mat.CRYSTAL);
		lamp(-25, 4);
		lamp(-25, -4);
	}

	private void market() {
		round(33, 0, 10.5, 0, 0, Mat.CLAY_DARK);
		disc(33, 0, 9.5, (x, z, far, angle) -> set(x, 0, z, far > 5.4 && far < 6.4 ? Mat.PAVING_LIT : Mat.PAVING));
		int[][] stalls = {{28, -9, 1}, {38, -9, 1}, {28, 9, -1}, {38, 9, -1}};
		for (int i = 0; i < stalls.length; i++) {
			int x = stalls[i][0], z = stalls[i][1], front = stalls[i][2];
			box(x - 2, 0, z - 1, x + 2, 0, z + 1, Mat.CLAY_DARK);
			for (int side = -2; side <= 2; side += 4) for (int depth = -1; depth <= 1; depth += 2) box(x + side, 1, z + depth, x + side, 3, z + depth, Mat.WOOD);
			for (int a = -3; a <= 3; a++) for (int b = -2; b <= 2; b++) set(x + a, 4, z + b, (a + 9) % 2 == 0 ? Mat.AWNING : Mat.AWNING_PALE);
			box(x - 1, 5, z - 1, x + 1, 5, z + 1, Mat.AWNING);
			set(x - 1, 1, z - front, Mat.POT);
			set(x + 1, 1, z - front, Mat.WOOD);
			set(x, 1, z - front, Mat.STALL);
			set(x + 1, 2, z - front, Mat.POT);
		}
		// A tree gives shade in the middle.
		ring(33, 0, 2.3, 1.3, 1, 1, Mat.CARVED);
		round(33, 0, 1.3, 1, 1, Mat.HERB_SOIL);
		box(33, 1, 0, 33, 6, 0, Mat.TRUNK);
		disc(33, 0, 4.4, (x, z, far, angle) -> {
			set(x, 6, z, get(x, 6, z) == Mat.TRUNK ? Mat.TRUNK : Mat.LEAVES);
			if (far < 3) set(x, 7, z, Mat.LEAVES);
		});
	}

	/** The cliff, the falls, the stream they feed and the pond it ends in. */
	private void falls() {
		disc(0, 0, CORE, (x, z, far, angle) -> {
			double dx = x - 42, dz = z + 34, d = Math.hypot(dx * 0.9, dz);
			double bumps = Math.sin(x * 0.9) * 0.7 + Math.cos(z * 0.8 + 1) * 0.7;
			int height = (int) Math.round(Math.clamp((14 - d + bumps) * 2.3, 0, 17) - (d < 9 ? Math.max(0, bumps) : 0));
			// It stops short of the circle, which is open to the south-west.
			if (Math.hypot(x - ARENA[0], z - ARENA[2]) < 12.2) height = 0;
			if (far > CORE - 3) height = Math.min(height, (int) ((CORE - far) * 4));
			if (height <= 0) return;
			// Bare above: a savanna sows trees wherever there is grass, and one up there would stick out of the dome.
			for (int y = 1; y <= height; y++) set(x, y, z, y == height && height < 6 ? Mat.GRASS : (y + (int) (bumps * 2)) % 5 == 0 ? Mat.ORE_ROCK : Mat.ROCK);
		});
		// Down there it runs from the basin to the pond.
		double[][] stream = {{37, -19}, {43, -12}, {45, -3}, {44, 8}, {40, 18}, {37, 26}};
		for (int i = 0; i + 1 < stream.length; i++) for (double t = 0; t <= 1; t += 0.04) {
			int cx = (int) Math.round(stream[i][0] + (stream[i + 1][0] - stream[i][0]) * t), cz = (int) Math.round(stream[i][1] + (stream[i + 1][1] - stream[i][1]) * t);
			disc(cx, cz, 1.6, (x, z, far, angle) -> bed(x, z));
		}
		disc(36, 27, 5.6, (x, z, far, angle) -> bed(x, z));
	}

	/** One block deep: nobody drowns there, and one climbs out anywhere. */
	private void bed(int x, int z) {
		if (get(x, 1, z) != Mat.AIR) return;
		set(x, 0, z, Mat.WATER);
		set(x, -1, z, Mat.CLAY_DARK);
	}

	private void arena() {
		int cx = ARENA[0], cz = ARENA[2];
		disc(cx, cz, 11.6, (x, z, far, angle) -> {
			box(x, 1, z, x, 22, z, Mat.AIR);
			if (far > 9.6) {
				if (get(x, 0, z) != Mat.WATER) set(x, 0, z, Mat.CLAY_DARK);
			} else if (far > ARENA_RADIUS + 0.6) bed(x, z);
			else set(x, 0, z, far > ARENA_RADIUS - 0.4 ? Mat.PAVING_LIT : Math.abs(far - 3) < 0.5 ? Mat.CARVED : Mat.PAVING);
		});
		// The falls, from the lip of the cliff.
		for (int i = -3; i <= 3; i++) {
			int x = cx + 9 + i / 2, z = cz - 9 + i;
			int y = 17;
			box(x, 1, z, x, 16, z, Mat.FALLS);
			bed(x, z);
			set(x, y, z, Mat.WATER);
			// What it runs over, and what keeps it from running elsewhere.
			for (int a = 0; a <= 3; a++) {
				box(x + 1 + a, 1, z - a / 2, x + 1 + a, 16, z - a / 2, Mat.ROCK);
				set(x + 1 + a, 17, z - a / 2, a < 3 ? Mat.WATER : Mat.ORE_ROCK);
				set(x + 1 + a, 18, z - a / 2, Mat.AIR);
			}
		}
		for (int end = -4; end <= 4; end += 8) {
			int x = cx + 9 + end / 2, z = cz - 9 + end;
			box(x, 0, z, x + 4, 18, z, Mat.ORE_ROCK);
			set(x + 2, 19, z, Mat.ROCK);
		}
		for (int x = cx + 4; x <= cx + 16; x++) for (int z = cz - 16; z <= cz - 2; z++) if (get(x, 17, z) == Mat.WATER) {
			for (int[] side : new int[][] {{1, 0}, {0, 1}, {0, -1}}) {
				Mat beside = get(x + side[0], 17, z + side[1]);
				if (beside == Mat.AIR || beside == Mat.KEEP) box(x + side[0], 12, z + side[1], x + side[0], 17, z + side[1], Mat.ROCK);
			}
			if (!get(x, 16, z).solid()) set(x, 16, z, get(x, 16, z) == Mat.FALLS ? Mat.FALLS : Mat.ROCK);
			Mat out = get(x - 1, 17, z);
			if ((out == Mat.AIR || out == Mat.KEEP) && get(x, 16, z) == Mat.FALLS) set(x - 1, 17, z, Mat.CARVED);
		}
		// One comes over the water from the city, and the king's side is opposite.
		way(22, -18, cx, cz, 1.9);
		for (int side = -1; side <= 1; side += 2) {
			int x = cx - 8 + (side > 0 ? 4 : 0), z = cz + 8 - (side > 0 ? 0 : 4);
			box(x, 1, z, x, 4, z, Mat.METAL);
			set(x, 5, z, Mat.LAMP);
			set(x, 3, z, Mat.METAL_LIT);
		}
		// Two rows for those who watch.
		disc(cx, cz, 14.4, (x, z, far, angle) -> {
			if (far > 11.6 && x - cx < 3 && z - cz < -5 && x > 19) {
				set(x, 1, z, Mat.CLAY_DARK);
				if (far > 13) set(x, 2, z, Mat.CLAY_DARK);
			}
		});
	}

	/** A walled garden under ribs of metal, where the herb grows. */
	private void garden() {
		int cx = -32, cz = -28;
		round(cx, cz, 11.5, 1, 14, Mat.AIR);
		disc(cx, cz, 11.5, (x, z, far, angle) -> {
			if (far > 10.4) box(x, 1, z, x, 3, z, Mat.CLAY);
			if (far > 10.4) set(x, 4, z, Mat.CARVED);
			boolean cross = Math.abs(x - cx) <= 1 || Math.abs(z - cz) <= 1, round = far > 5.2 && far < 6.8;
			set(x, 0, z, far > 10.4 ? Mat.CLAY_DARK : cross || round || far < 2.5 ? Mat.PAVING : Mat.GRASS);
			if (far <= 10.4 && !cross && !round && far >= 2.5) {
				boolean bed = far > 7.6 && far < 9.8 || far > 3 && far < 4.8;
				if (bed) {
					set(x, 0, z, Mat.HERB_SOIL);
					if (Math.floorMod(x * 5 + z * 3, 7) == 0) set(x, 1, z, Mat.HERB);
					else if (Math.floorMod(x + z * 2, 5) == 0) set(x, 1, z, Mat.FLOWER);
				}
			}
		});
		// Eight ribs that meet above, each block against the one before.
		for (int rib = 0; rib < 8; rib++) {
			int px = cx, py = 13, pz = cz;
			set(px, py, pz, Mat.METAL_LIT);
			for (double r = 0; r <= 11; r += 0.1) {
				int x = cx + (int) Math.round(Math.cos(rib * Math.PI / 4) * r), z = cz + (int) Math.round(Math.sin(rib * Math.PI / 4) * r);
				int y = 4 + (int) Math.round(Math.sqrt(Math.max(0, 11 * 11 - r * r)) * 0.8);
				while (px != x || py != y || pz != z) {
					if (px != x) px += Integer.signum(x - px);
					else if (pz != z) pz += Integer.signum(z - pz);
					else py += Integer.signum(y - py);
					if (py > 4) set(px, py, pz, py % 3 == 0 ? Mat.METAL_LIT : Mat.METAL);
				}
			}
		}
		// The oldest of them all has the middle for itself.
		round(cx, cz, 1.5, 1, 1, Mat.CARVED);
		set(cx, 1, cz, Mat.HERB_SOIL);
		set(cx, 2, cz, Mat.HERB);
		// In, from the plaza.
		for (int i = 7; i <= 13; i++) for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
			int x = cx + i * 3 / 4 + a, z = cz + i * 2 / 3 + b;
			box(x, 1, z, x, 3, z, Mat.AIR);
			set(x, 0, z, Mat.PAVING);
		}
		way(-10, -10, cx + 6, cz + 5, 1.9);
		for (int[] at : new int[][] {{-7, 7}, {7, -7}, {-7, -7}}) {
			box(cx + at[0], 1, cz + at[1], cx + at[0], 2, cz + at[1], Mat.METAL);
			set(cx + at[0], 3, cz + at[1], Mat.LAMP);
		}
	}

	/** Stairs under an arch, down to where the metal comes from. */
	private void mine() {
		int z0 = 26;
		// What stands above the stairs.
		box(-20, 1, z0 - 3, -8, 5, z0 + 3, Mat.CLAY);
		box(-20, 6, z0 - 3, -8, 6, z0 + 3, Mat.CLAY_DARK);
		box(-18, 7, z0 - 2, -10, 7, z0 + 2, Mat.CARVED);
		box(-20, 3, z0 - 3, -8, 3, z0 + 3, Mat.CARVED);
		box(-19, 1, z0 - 1, -8, 4, z0 + 1, Mat.AIR);
		box(-7, 1, z0 - 2, -7, 5, z0 - 2, Mat.METAL);
		box(-7, 1, z0 + 2, -7, 5, z0 + 2, Mat.METAL);
		box(-7, 5, z0 - 2, -7, 5, z0 + 2, Mat.METAL_LIT);
		box(-9, 0, z0 - 1, -7, 0, z0 + 1, Mat.PAVING);
		// Down to the west, one step after the other, always three wide and four high.
		for (int i = 0; i < 18; i++) {
			int x = -10 - i, y = -i;
			box(x, y - 1, z0 - 2, x, y + 5, z0 + 2, y + 5 < 1 ? Mat.ORE_ROCK : Mat.CLAY);
			if (y + 5 > 0) box(x, 1, z0 - 1, x, 4, z0 + 1, Mat.AIR);
			box(x, y - 1, z0 - 1, x, y - 1, z0 + 1, Mat.CLAY_DARK);
			box(x, y, z0 - 1, x, y, z0 + 1, Mat.STAIR_EAST);
			box(x, y + 1, z0 - 1, x, y + 4, z0 + 1, Mat.AIR);
			if (i % 4 == 2) {
				set(x, y + 3, z0 - 2, Mat.LAMP);
				set(x, y + 3, z0 + 2, Mat.LAMP);
			}
		}
		// The cave.
		int cx = -39, floor = -18;
		disc(cx, z0, 12.6, (x, z, far, angle) -> {
			int roof = floor + 3 + (int) Math.round(Math.sqrt(Math.max(0, 11.4 * 11.4 - far * far)) * 0.72 + Math.sin(x * 1.1) * 0.6);
			boolean stairs = x >= -27 && Math.abs(z - z0) <= 1;
			for (int y = floor - 1; y <= roof + 1; y++) {
				boolean in = far < 11 && y > floor && y <= roof;
				if (in) set(x, y, z, Mat.AIR);
				else if (!stairs || y <= floor) set(x, y, z, y == floor && far < 11 ? Mat.CLAY_DARK : Math.floorMod(x * 7 + y * 13 + z * 5, 11) == 0 ? Mat.VIBRANIUM : Mat.ORE_ROCK);
			}
			if (far > 6 && far < 7.4) set(x, floor, z, Mat.PAVING);
			// The mound of metal, with what grew on it.
			double hill = (4.6 - Math.hypot((x - cx + 1) * 0.9, z - z0)) * 1.25 + Math.sin(x * 2.1 + z) * 0.5;
			for (int y = 1; y <= hill; y++) set(x, floor + y, z, Math.floorMod(x * 3 + y * 5 + z * 11, 4) == 0 ? Mat.CRYSTAL : Math.floorMod(x + y * 3 + z * 2, 3) == 0 ? Mat.VIBRANIUM : Mat.ORE_ROCK);
		});
		box(-28, floor, z0 - 1, -26, floor, z0 + 1, Mat.PAVING);
		box(-28, floor + 1, z0 - 1, -28, floor + 4, z0 + 1, Mat.AIR);
		for (int i = 0; i < 6; i++) {
			double angle = 0.5 + i * Math.PI / 3;
			int x = cx + (int) Math.round(Math.cos(angle) * 9), z = z0 + (int) Math.round(Math.sin(angle) * 9);
			box(x, floor + 1, z, x, floor + 2, z, Mat.METAL);
			set(x, floor + 3, z, Mat.LAMP);
		}
	}

	/** Where people live: round houses under thatch, and towers with their terraces. */
	private void quarters() {
		house(-13, 40, 3.6, 0);
		house(14, 37, 3.6, 2);
		house(-24, 38, 3.6, 0);
		house(24, 39, 3.6, 2);
		house(13, 22, 3.6, 2);
		house(-42, -12, 3.0, 1);
		house(22, 16, 3.6, 3);
		house(-26, 12, 3.6, 3);
		tower(23, 27, 4.4, 30);
		tower(21, -9, 4.2, 26);
		tower(-20, 16, 4.4, 32);
	}

	/** @param door 0 east, 1 south, 2 west, 3 north */
	private void house(int cx, int cz, double radius, int door) {
		round(cx, cz, radius + 1, 0, 0, Mat.CLAY_DARK);
		ring(cx, cz, radius, radius - 1.1, 1, 4, Mat.CLAY);
		ring(cx, cz, radius, radius - 1.1, 3, 3, Mat.CARVED);
		round(cx, cz, radius - 1.1, 1, 4, Mat.AIR);
		round(cx, cz, radius - 1.1, 0, 0, Mat.WOOD);
		int top = (int) Math.ceil(radius) + 1;
		for (int i = 0; i <= top; i++) {
			double r = (radius + 1.2) * (1 - (double) i / (top + 0.6));
			ring(cx, cz, r, r - 1.9, 5 + i, 5 + i, Mat.THATCH);
		}
		set(cx, 6 + top, cz, Mat.METAL_LIT);
		int dx = door == 0 ? 1 : door == 2 ? -1 : 0, dz = door == 1 ? 1 : door == 3 ? -1 : 0, r = (int) Math.floor(radius);
		for (int i = r - 1; i <= r + 1; i++) {
			box(cx + dx * i, 1, cz + dz * i, cx + dx * i, 2, cz + dz * i, Mat.AIR);
			set(cx + dx * i, 0, cz + dz * i, Mat.PAVING);
		}
		// Windows across from each other, a light inside, something to sit by.
		for (int side = -1; side <= 1; side += 2) set(cx + dz * side * r, 2, cz + dx * side * r, Mat.WINDOW);
		set(cx - dx * (r - 1), 1, cz - dz * (r - 1), Mat.POT);
		hanging.add(new int[] {cx, 5, cz});
		// To the nearest way.
		double px = cx + dx * (r + 1), pz = cz + dz * (r + 1);
		way(px, pz, px + dx * 3, pz + dz * 3, 1.1);
		double far = Math.hypot(px, pz);
		if (Math.abs(cx) < 26 && cz > 20) way(px + dx * 2, pz, dx > 0 ? -2 : 2, pz, 1.1);
		else if (far > 34) way(px + dx * 2, pz + dz * 2, (px + dx * 2) / Math.hypot(px + dx * 2, pz + dz * 2) * 49, (pz + dz * 2) / Math.hypot(px + dx * 2, pz + dz * 2) * 49, 1.1);
		else way(px + dx * 2, pz + dz * 2, px + dx * 2, 0, 1.1);
	}

	/** One climbs it by ladders, floor after floor, up to the terrace under its crown. */
	private void tower(int cx, int cz, double radius, int top) {
		round(cx, cz, radius + 1, 0, 0, Mat.CLAY_DARK);
		for (int y = 1; y <= top; y++) {
			int floor = y % 6, up = y;
			disc(cx, cz, radius, (x, z, far, angle) -> {
				boolean shell = far > radius - 1.2, pane = Math.abs(Math.sin(angle * 3)) > 0.72;
				set(x, up, z, shell ? floor == 0 ? Mat.CARVED : floor == 1 || floor == 5 ? Mat.CLAY : pane ? Mat.WINDOW : Mat.CLAY : floor == 0 ? Mat.WOOD : Mat.AIR);
			});
			if (floor == 0 && y < top) {
				ring(cx, cz, radius + 1.6, radius, y, y, y % 12 == 0 ? Mat.METAL : Mat.CLAY_DARK);
				set(cx + 1, y - 1, cz + 1, Mat.LAMP);
			}
		}
		// The terrace: open all around, its roof on four posts.
		int t = top - top % 6;
		round(cx, cz, radius + 1.6, t + 1, top + 12, Mat.AIR);
		round(cx, cz, radius + 1.6, t, t, Mat.METAL);
		ring(cx, cz, radius + 1.6, radius + 0.5, t + 1, t + 1, Mat.GLASS);
		for (int a = -1; a <= 1; a += 2) for (int b = -1; b <= 1; b += 2) box(cx + a * 3, t + 1, cz + b * 3, cx + a * 3, t + 4, cz + b * 3, Mat.METAL);
		for (int i = 0; i <= 5; i++) {
			double r = (radius + 2) * (1 - i / 6.0);
			ring(cx, cz, r, r - 2.2, t + 5 + i, t + 5 + i, Mat.THATCH);
		}
		set(cx, t + 11, cz, Mat.METAL_LIT);
		set(cx, t + 12, cz, Mat.METAL);
		hanging.add(new int[] {cx, t + 5, cz});
		// Ladders on a post in the middle.
		box(cx, 1, cz - 1, cx, t, cz - 1, Mat.WOOD);
		box(cx, 1, cz, cx, t, cz, Mat.LADDER_NORTH);
		// The door, towards the middle of the city.
		boolean along = Math.abs(cx) > Math.abs(cz);
		int dx = along ? -Integer.signum(cx) : 0, dz = along ? 0 : -Integer.signum(cz), r = (int) Math.floor(radius);
		for (int i = r - 1; i <= r + 1; i++) {
			box(cx + dx * i, 1, cz + dz * i, cx + dx * i, 3, cz + dz * i, Mat.AIR);
			set(cx + dx * i, 0, cz + dz * i, Mat.PAVING);
		}
		double px = cx + dx * (r + 1), pz = cz + dz * (r + 1);
		way(px, pz, dx != 0 ? 0 : px, dx != 0 ? pz : Math.abs(cx) > 14 ? 0 : pz, 1.1);
	}

	private void greenery() {
		int[][] trees = {{-9, 30}, {9, 30}, {-9, 44}, {9, 44}, {-30, 34}, {31, 38}, {17, 9}, {-18, 6}, {44, -9}, {-44, 18}, {-20, -30}, {21, -33}, {-24, -42}, {25, -43}, {-42, 28}, {18, 31}, {-12, 34},
				{30, 20}, {-46, -4}, {-12, -16}, {12, -16}};
		for (int i = 0; i < trees.length; i++) planted(trees[i][0], trees[i][1], 5 + i % 3);
		for (int i = 0; i < 28; i++) {
			double angle = i * Math.PI / 14 + 0.1;
			lamp((int) Math.round(Math.cos(angle) * 47), (int) Math.round(Math.sin(angle) * 47));
		}
		disc(0, 0, CORE - 1, (x, z, far, angle) -> {
			if (get(x, 0, z) != Mat.GRASS || get(x, 1, z) != Mat.AIR) return;
			int h = Math.floorMod((x * 73856093) ^ (z * 19349663), 100);
			if (nearWater(x, z) && h < 40) set(x, 1, z, Mat.REEDS);
			else if (h < 2) set(x, 1, z, Mat.FLOWER);
			else if (h < 4) set(x, 1, z, Mat.FLOWER_RED);
		});
	}

	private boolean nearWater(int x, int z) {
		return get(x + 1, 0, z) == Mat.WATER || get(x - 1, 0, z) == Mat.WATER || get(x, 0, z + 1) == Mat.WATER || get(x, 0, z - 1) == Mat.WATER;
	}

	/** Places without anybody: for the tests. */
	static List<int[]> spots() {
		List<int[]> spots = new ArrayList<>();
		for (Place place : Place.values()) spots.add(new int[] {place.x, place.y, place.z});
		for (Post post : POSTS) spots.add(new int[] {post.x(), post.y(), post.z()});
		return spots;
	}
}
