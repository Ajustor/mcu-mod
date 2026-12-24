package com.mcumod.phases.phase3.asgard;

/**
 * What stands where in Asgard. The whole realm is a pure function of the coordinates, so that each chunk draws its own
 * slice of a palace or of a bridge without knowing about its neighbours. No game class here: it is drawn on worker threads,
 * and can be looked at without the game.
 * <p>
 * South to north: the observatory on its rock beyond the edge of the sea, the rainbow bridge, the gate, the avenue, the
 * palace. All around the sea, islands without end.
 */
public final class AsgardPlan {

	/** What a block is made of; {@link AsgardGenerator} gives each its block. */
	public enum Mat {
		AIR, WATER, FALLS, ROCK, URU, DIRT, GRASS, SAND, FLOWER, LOG, LEAVES,
		MARBLE, PAVING, GOLD, TRIM, PILLAR, GLASS, LAMP, CARPET, THRONE, BRAZIER, SHELF, LAVA, ANVIL, FORGE, BENCH, NEEDLE,
		RED, ORANGE, YELLOW, GREEN, CYAN, BLUE, VIOLET;

		private static final Mat[] RAINBOW = {RED, ORANGE, YELLOW, GREEN, CYAN, BLUE, VIOLET};
	}

	/** Highest block of water. */
	public static final int SEA = 63;
	/** Radius of the sea: beyond, it falls. */
	public static final int EDGE = 200;
	/** Where one walks: the first free block above the streets, the bridge and the floors. */
	public static final int GROUND = 71;
	public static final int LOWEST = 0, HIGHEST = 255;

	private static final int ISLAND_Z = -34, ISLAND = 100, WALL = 88;
	private static final int GATE_Z = ISLAND_Z + WALL;
	/** Middle of the observatory. */
	public static final int OBSERVATORY_Z = 216;
	private static final int DOME = 15;
	/** Front wall of the palace, and the row of its towers. */
	public static final int HALL_FRONT = -56, HALL_BACK = -92, HALL = 26, HALL_TOP = GROUND + 26, PIPES_Z = -100;
	/** Middle of the smith's workshop, west of the avenue. */
	public static final int FORGE_X = -18, FORGE_Z = 30;
	private static final int PLOT = 20, CELL = 84;

	private AsgardPlan() {
	}

	/** The things decided once for a column, then its blocks from bottom to top. */
	public static final class Column {
		private final int x, z;
		private final double r, city;
		private final int seabed, under, soil;
		private final boolean falls;
		private final int fallsEnd;
		private final Isle isle;
		private final double isleDistance;
		private final boolean globe, path;

		private Column(int x, int z) {
			this.x = x;
			this.z = z;
			r = Math.hypot(x, z);
			city = Math.hypot(x, z - ISLAND_Z);
			double shore = ISLAND + 9 * (noise(x / 23.0, z / 23.0, 1) - 0.5) * 2;
			double inside = Math.max(0, 1 - r / EDGE * (r / EDGE));
			under = r > EDGE ? 0 : (int) (SEA - 7 - 52 * Math.pow(inside, 0.7) - 9 * noise(x / 9.0, z / 9.0, 2) * Math.min(1, inside * 6));
			seabed = r > EDGE - 2.2 ? SEA : (int) (SEA - Math.min(9, 1 + (EDGE - r) / 5) - 2 * noise(x / 7.0, z / 7.0, 3));
			soil = city < shore ? (int) Math.min(GROUND - 1, SEA + (shore - city) / 2.2) : 0;
			falls = r > EDGE && r <= EDGE + 1.5;
			double angle = Math.atan2(z, x) * 40;
			fallsEnd = falls ? (int) (SEA - 18 - 42 * noise(angle, 0, 4)) : 0;
			isle = r > EDGE + 6 ? Isle.near(x, z) : null;
			globe = Math.hypot(x, z - OBSERVATORY_Z) <= DOME + 8;
			path = Math.abs(x) <= 5 && z >= GATE_Z - 2 && z <= OBSERVATORY_Z;
			isleDistance = isle == null ? 0 : Math.hypot(x - isle.x, z - isle.z);
		}

		/** Nothing there from top to bottom. */
		public boolean isVoid() {
			return r > EDGE && !falls && !globe && !path && isle == null;
		}

		public Mat at(int y) {
			Mat built = globe ? observatory(x, y, z) : null;
			if (built == null && path) built = bridge(x, y, z);
			if (built == null && city < ISLAND) built = town(x, y, z, city);
			if (built != null) return built;
			if (r <= EDGE) {
				if (y < under) return Mat.AIR;
				if (soil > 0 && y <= soil) return y < soil - 3 ? Mat.ROCK : soil < SEA + 3 ? Mat.SAND : y < soil ? Mat.DIRT : Mat.GRASS;
				return y <= seabed ? y > seabed - 2 && r < EDGE - 3 ? Mat.SAND : Mat.ROCK : y <= SEA ? Mat.WATER : Mat.AIR;
			}
			if (falls && y <= SEA && y >= fallsEnd) return Mat.FALLS;
			return isle == null ? Mat.AIR : isle.at(x, y, z, isleDistance);
		}
	}

	public static Column column(int x, int z) {
		return new Column(x, z);
	}

	// ------------------------------------------------------------------------------------------- the observatory

	/** A golden globe open to the north, on a spire of rock beyond the edge; its needle points at the stars. */
	private static Mat observatory(int x, int y, int z) {
		int dz = z - OBSERVATORY_Z;
		double d = Math.hypot(x, dz);
		if (d > DOME + 8) return null;
		int floor = GROUND - 1;
		if (y < floor) {
			int depth = floor - y;
			double width = depth <= 2 ? DOME + 3 : (DOME + 2) * Math.pow(Math.max(0, 1 - depth / 62.0), 0.8) + 3 * (noise(x / 5.0 + y / 6.0, z / 5.0, 5) - 0.5);
			if (depth <= 2) return d <= width ? depth == 1 ? Mat.GOLD : Mat.TRIM : null;
			return d <= width ? Mat.ROCK : null;
		}
		if (y == floor) {
			if (d > DOME + 3) return null;
			double turn = Math.atan2(dz, x) * 6 / Math.PI;
			if (d > 10 && d < 11.5 && Math.abs(turn - Math.rint(turn)) < 0.2) return Mat.LAMP;
			if (d < 9.5) return ((int) d + (int) Math.floor(Math.atan2(dz, x) * 4 / Math.PI + 8)) % 2 == 0 ? Mat.GOLD : Mat.TRIM;
			return Mat.PAVING;
		}
		boolean door = dz < 0 && Math.abs(x) <= 3 && y < GROUND + 7;
		double up = y - GROUND + 1;
		double globe = Math.sqrt(d * d + (up - 5) * (up - 5) * (up > 5 ? 1.0 : 0.3));
		if (globe <= DOME && globe > DOME - 1.3) {
			if (door) return Mat.AIR;
			double turn = Math.atan2(dz, x) * 8 / Math.PI;
			boolean rib = Math.abs(turn - Math.rint(turn)) < 0.16;
			return rib ? Mat.PILLAR : up > 6 && up < 13 ? Mat.GLASS : ((int) up) % 5 == 0 ? Mat.TRIM : Mat.GOLD;
		}
		// The needle, leaning over the void.
		if (up > 14) {
			double along = (up - 14) / 26.0;
			double cz = OBSERVATORY_Z + along * 15;
			double thick = 3.2 * (1 - along);
			if (along <= 1 && Math.hypot(x, z - cz) < thick) return thick < 1.2 ? Mat.LAMP : Mat.NEEDLE;
		}
		if (globe <= DOME) {
			// Where the sword is set: three steps around the middle.
			if (y == GROUND && d < 2.6) return d < 1.2 ? Mat.LAMP : Mat.TRIM;
			if (y == GROUND + 14 && d < 1) return Mat.LAMP;
			return Mat.AIR;
		}
		if (door && d < DOME + 4) return Mat.AIR;
		return null;
	}

	// ------------------------------------------------------------------------------------------------ the bridge

	private static Mat bridge(int x, int y, int z) {
		if (z < GATE_Z - 2 || z > OBSERVATORY_Z - DOME + 1 || Math.abs(x) > 5) return null;
		int side = Math.abs(x);
		if (y == GROUND - 1) return side == 5 ? Mat.GOLD : side == 4 ? Mat.TRIM : Mat.RAINBOW[x + 3];
		if (y == GROUND - 2 && side <= 5) return side >= 4 ? Mat.GOLD : z % 12 == 0 ? Mat.LAMP : null;
		if (side == 5 && y == GROUND) return z % 12 == 0 ? Mat.PILLAR : Mat.TRIM;
		if (side == 5 && z % 12 == 0 && y <= GROUND + 3) return y == GROUND + 3 ? Mat.LAMP : Mat.PILLAR;
		return y > GROUND - 1 && y < GROUND + 6 ? Mat.AIR : null;
	}

	// -------------------------------------------------------------------------------------------------- the town

	private static Mat town(int x, int y, int z, double city) {
		if (y < GROUND - 1) return null;
		if (city > WALL + 2.5) return null;
		boolean avenue = Math.abs(x) <= 6 && z > HALL_FRONT;
		if (city > WALL - 1.5) return wall(x, y, z, city);
		Mat palace = palace(x, y, z);
		if (palace != null) return palace;
		if (y == GROUND - 1 && avenue) return Math.abs(x) == 6 ? Mat.GOLD : x == 0 && z % 2 == 0 ? Mat.TRIM : Mat.PAVING;
		if (avenue) {
			if (Math.abs(x) == 6 && Math.floorMod(z, 14) == 7) return y < GROUND + 5 ? Mat.PILLAR : y == GROUND + 5 ? Mat.BRAZIER : null;
			return null;
		}
		if (Math.abs(x) <= 60 && z > HALL_BACK - 22 && z < HALL_FRONT + 6) return y == GROUND - 1 ? Mat.PAVING : null; // the palace's square
		return plot(x, y, z);
	}

	/** Walls of gold around the town, taller at the gate. */
	private static Mat wall(int x, int y, int z, double city) {
		boolean gate = z > ISLAND_Z && Math.abs(x) <= 16;
		int top = gate ? GROUND + 24 - Math.max(0, Math.abs(x) - 9) * 2 : GROUND + 9;
		if (gate && Math.abs(x) <= 5 && y >= GROUND && y < GROUND + 13 - Math.max(0, Math.abs(x) - 2)) return Mat.AIR;
		if (y == GROUND - 1) return Mat.PAVING;
		if (y > top + 2) return null;
		double turn = Math.atan2(z - ISLAND_Z, x) * 30 / Math.PI;
		boolean buttress = Math.abs(turn - Math.rint(turn)) < 0.17;
		if (y > top) return buttress ? y == top + 2 ? Mat.LAMP : Mat.PILLAR : null;
		if (city > WALL + 1.5 || city < WALL - 0.5) return buttress || gate ? Mat.PILLAR : y == top ? Mat.TRIM : null;
		return y == top || y == GROUND ? Mat.TRIM : (y - GROUND) % 4 == 0 ? Mat.TRIM : Mat.GOLD;
	}

	// ------------------------------------------------------------------------------------------------- the palace

	private static Mat palace(int x, int y, int z) {
		Mat pipes = pipes(x, y, z);
		if (pipes != null) return pipes;
		int side = Math.abs(x);
		if (side > HALL + 2 || z < HALL_BACK || z > HALL_FRONT + 4) return null;
		if (z > HALL_FRONT) { // the porch
			if (side > 14) return null;
			if (y == GROUND - 1) return Mat.TRIM;
			if (z == HALL_FRONT + 3 && side % 6 == 2 && y < GROUND + 18) return Mat.PILLAR;
			return y == GROUND + 18 ? Mat.GOLD : y == GROUND + 19 && (z == HALL_FRONT + 4 || side == 14) ? Mat.TRIM : null;
		}
		int vault = HALL_TOP - (int) (side * side / 60.0);
		if (y > vault + 1) return null;
		if (y > vault - 1) return z % 6 == 0 ? Mat.TRIM : side <= 3 ? Mat.GLASS : Mat.GOLD;
		boolean shell = side >= HALL || z == HALL_BACK || z == HALL_FRONT;
		if (y == GROUND - 1) return side <= 2 && z > HALL_BACK + 9 ? Mat.CARPET : (side + Math.abs(z)) % 6 == 0 ? Mat.GOLD : Mat.PAVING;
		if (side > HALL) return z % 6 == 0 ? Mat.PILLAR : null;
		if (shell) {
			if (z == HALL_FRONT && side <= 4 && y < GROUND + 12 - (side == 4 ? 2 : 0)) return Mat.AIR;
			boolean window = side == HALL && Math.floorMod(z, 6) >= 2 && Math.floorMod(z, 6) <= 4 && y > GROUND + 4 && y < GROUND + 15
					|| z == HALL_FRONT && side >= 8 && side % 6 >= 2 && side % 6 <= 4 && y > GROUND + 4 && y < GROUND + 14;
			return window ? Mat.GLASS : (y - GROUND) % 6 == 5 ? Mat.TRIM : Mat.GOLD;
		}
		// The throne room: two rows of columns, and Hlidskjalf at the far end.
		if (side >= 13 && side <= 14 && Math.floorMod(z, 7) <= 1 && z > HALL_BACK + 4 && z < HALL_FRONT - 2) return y == GROUND || y == GROUND + 1 ? Mat.TRIM : Mat.PILLAR;
		if (side >= 12 && side <= 15 && Math.floorMod(z, 7) <= 1 && y == GROUND + 14 && z > HALL_BACK + 4 && z < HALL_FRONT - 2) return Mat.LAMP;
		int back = z - HALL_BACK;
		if (back <= 9) {
			int step = Math.min(4, (9 - back) / 2 + 1);
			int reach = 11 - step;
			if (side <= reach && y < GROUND + step) return y == GROUND + step - 1 && side <= 2 ? Mat.CARPET : Mat.TRIM;
			if (back <= 3 && back >= 1) {
				int seat = GROUND + step;
				if (side <= 1 && y == seat && back >= 2) return Mat.THRONE;
				if (side == 2 && y <= seat + 1 && back >= 2) return Mat.PILLAR;
				if (back == 1 && side <= 5 && y < seat + 12 - side * 2) return side % 2 == 0 ? Mat.GOLD : Mat.PILLAR;
			}
			if (back == 6 && side == 7 && y == GROUND + step) return Mat.BRAZIER;
		}
		return Mat.AIR;
	}

	/** The towers side by side like the pipes of an organ, the tallest in the middle, cut slantwise. */
	private static Mat pipes(int x, int y, int z) {
		int i = Math.clamp(Math.round(x / 9f), -6, 6);
		int rank = Math.abs(i);
		int cx = i * 9, cz = PIPES_Z + rank * rank / 5;
		double d = Math.hypot(x - cx, z - cz);
		double radius = 5.4 - rank * 0.12;
		if (d > radius) return null;
		if (y == GROUND - 1) return Mat.PAVING;
		int top = GROUND + 146 - rank * 17 + (rank % 2 == 1 ? 6 : 0) - (int) ((z - cz) * 1.4);
		if (y > top) return null;
		if (d < radius - 1.4 && y < top - 1) return y % 24 == 0 ? Mat.LAMP : Mat.AIR;
		if (y >= top - 1) return Mat.TRIM;
		int tall = (y - GROUND) % 12;
		if (z > cz + radius - 1.6 && Math.abs(x - cx) <= 0 && tall >= 3 && tall <= 9 && y > HALL_TOP) return Mat.GLASS;
		return tall == 0 ? Mat.TRIM : Math.floorMod(x - cx, 3) == 1 ? Mat.PILLAR : Mat.GOLD;
	}

	// ----------------------------------------------------------------------------------------------- town plots

	private static Mat plot(int x, int y, int z) {
		int px = Math.floorDiv(x - 8, PLOT), pz = Math.floorDiv(z, PLOT);
		if (x < 0) px = -1 - Math.floorDiv(-x - 8, PLOT); // the same on both sides of the avenue
		int mx = x >= 0 ? px * PLOT + 8 + PLOT / 2 : (px + 1) * PLOT - 8 - PLOT / 2, mz = pz * PLOT + PLOT / 2;
		int dx = x - mx, dz = z - mz;
		int half = PLOT / 2 - 2; // the streets are what is left
		boolean street = Math.abs(dx) > half || Math.abs(dz) > half;
		double out = Math.hypot(mx, mz - ISLAND_Z);
		if (y == GROUND - 1 && (street || out > WALL - 13)) return out > WALL - 13 && !street ? Mat.GRASS : Mat.PAVING;
		if (street || out > WALL - 13) return street ? null : garden(dx, y, dz, px, pz, false);
		if (Math.abs(mx - FORGE_X) < PLOT / 2 && Math.abs(mz - FORGE_Z) < PLOT / 2) return forge(dx, y, dz);
		double kind = hash(px, pz, 11);
		if (kind < 0.40) return tower(dx, y, dz, px, pz, out);
		if (kind < 0.80) return house(dx, y, dz, px, pz);
		return garden(dx, y, dz, px, pz, true);
	}

	private static Mat tower(int dx, int y, int dz, int px, int pz, double out) {
		double radius = 5.2 + 1.6 * hash(px, pz, 12), d = Math.hypot(dx, dz);
		int tall = (int) (18 + 26 * hash(px, pz, 13) + 24 * (1 - out / WALL));
		int up = y - GROUND;
		if (up == -1) return d <= radius ? Mat.PAVING : Mat.MARBLE;
		int roof = up - tall;
		if (roof > 0) {
			double cap = radius * 1.1 * (1 - Math.pow(roof / (radius * 2.4), 1.6));
			if (d < 0.8 && roof < radius * 2.4 + 4) return roof > radius * 2.4 + 2 ? Mat.LAMP : Mat.PILLAR;
			return d <= cap ? roof == 1 ? Mat.TRIM : Mat.GOLD : null;
		}
		if (d > radius) return up == tall && d <= radius + 1.2 ? Mat.TRIM : null;
		boolean shell = d > radius - 1.3;
		if (!shell) return up % 10 == 9 ? up == 9 || d > 1.5 ? Mat.MARBLE : Mat.LAMP : up == 8 && d < 1 ? Mat.LAMP : Mat.AIR;
		if (dz > 0 && Math.abs(dx) <= 1 && up < 4) return Mat.AIR;
		if (up % 10 == 9) return Mat.TRIM;
		boolean slit = (Math.abs(dx) <= 0 || Math.abs(dz) <= 0) && up % 10 >= 3 && up % 10 <= 6;
		return slit ? Mat.GLASS : up < 9 ? Mat.MARBLE : hash(px, pz, 14) < 0.5 ? Mat.GOLD : up % 10 < 5 ? Mat.MARBLE : Mat.GOLD;
	}

	/** Pale walls under a vault of gold; the door is on the side of the avenue. */
	private static Mat house(int dx, int y, int dz, int px, int pz) {
		int door = px >= 0 ? -1 : 1;
		int w = 7, l = 6, tall = 6 + (int) (3 * hash(px, pz, 15));
		int ax = Math.abs(dx), az = Math.abs(dz), up = y - GROUND;
		if (up == -1) return ax <= w && az <= l ? Mat.PAVING : (ax + az) % 5 == 0 ? Mat.TRIM : Mat.GRASS;
		if (ax > w + 1 || az > l) return up == 0 && (dx * 7 + dz * 3 + px) % 9 == 0 && ax <= 8 && az <= 8 ? Mat.FLOWER : null;
		int vault = tall + (int) Math.round(Math.sqrt(Math.max(0, 42 - dz * dz)) * 0.8);
		if (up > vault) return null;
		if (ax > w) return up == vault || up == tall ? Mat.TRIM : null;
		if (up == vault) return ax == w || ax % 4 == 0 ? Mat.TRIM : Mat.GOLD;
		boolean end = ax == w, flank = az == l;
		if (end || flank) {
			if (dx == door * w && az <= 1 && up < 4) return Mat.AIR;
			if (end && flank) return Mat.PILLAR;
			boolean window = up >= 2 && up <= 4 && (end ? az >= 3 && az <= 4 : ax == 2 || ax == 3) || end && up > tall && up < vault - 1 && az <= 1;
			return window ? Mat.GLASS : up >= tall ? Mat.GOLD : up == 0 ? Mat.TRIM : Mat.MARBLE;
		}
		if (up == tall && ax == 0 && az == 0) return Mat.LAMP;
		if (dx == -door * (w - 1) && az <= 3) return up < 3 ? Mat.SHELF : Mat.AIR;
		if (up == 0 && ax <= 1 && az == 3) return Mat.BENCH;
		return Mat.AIR;
	}

	private static Mat garden(int dx, int y, int dz, int px, int pz, boolean fountain) {
		int up = y - GROUND;
		double d = Math.hypot(dx, dz);
		if (fountain && d < 4.5) {
			if (up == -1) return d < 3.5 ? Mat.WATER : Mat.TRIM;
			if (up == -2) return Mat.MARBLE;
			if (d >= 3.5 && up == 0) return Mat.TRIM;
			return d < 0.8 && up < 5 ? up == 4 ? Mat.LAMP : Mat.PILLAR : null;
		}
		if (up == -1) return fountain && (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) ? Mat.PAVING : Mat.GRASS;
		Mat tree = null;
		int spread = PLOT / 2 - 5;
		for (int i = 0; i < 4 && tree == null; i++) {
			if (hash(px * 4 + i, pz, 16) < 0.3) continue;
			tree = tree(dx - (i % 2 == 0 ? spread : -spread), up, dz - (i < 2 ? spread : -spread), 4 + (int) (3 * hash(px * 4 + i, pz, 17)), hash(px, pz * 4 + i, 18));
		}
		if (tree != null) return tree;
		return up == 0 && hash(dx + px * 31, dz + pz * 31, 19) < 0.16 && Math.min(Math.abs(dx), Math.abs(dz)) > 1 ? Mat.FLOWER : null;
	}

	private static Mat tree(int dx, int up, int dz, int trunk, double seed) {
		if (dx == 0 && dz == 0 && up >= 0 && up < trunk + 1) return Mat.LOG;
		double d = Math.sqrt(dx * dx + dz * dz + (up - trunk - 1) * (up - trunk - 1) * 1.5);
		return up >= trunk - 1 && d < 2.6 + seed * 0.8 && hash(dx * 3 + up, dz * 5, 20) < 0.93 ? Mat.LEAVES : null;
	}

	/** An open hall around a hearth: the smith's. */
	private static Mat forge(int dx, int y, int dz) {
		int ax = Math.abs(dx), az = Math.abs(dz), up = y - GROUND;
		if (up == -1) return ax <= 1 && az <= 1 ? Mat.LAVA : ax <= 2 && az <= 2 ? Mat.TRIM : Mat.MARBLE;
		if (up == -2 && ax <= 1 && az <= 1) return Mat.ROCK;
		boolean pillar = ax == 7 && (az == 7 || az == 2) || az == 7 && ax == 2;
		if (pillar && up < 8) return up == 0 || up == 7 ? Mat.TRIM : Mat.PILLAR;
		if (up == 0 && Math.max(ax, az) == 2) return ax == 2 && az == 2 ? Mat.TRIM : null;
		if (up >= 8 && up <= 15) {
			int in = 8 - (up - 8);
			int edge = Math.max(ax, az);
			if (edge == in || edge == in - 1 && up < 14) return edge == 8 ? Mat.TRIM : Mat.GOLD;
			return null;
		}
		if (up == 0 && dx == -5 && dz == -2) return Mat.FORGE;
		if (up == 0 && dx == -5 && dz == 1) return Mat.ANVIL;
		if (dx == -6 && az <= 5 && az >= 4 && up < 2) return Mat.SHELF;
		return up == 7 && ax == 5 && az == 5 ? Mat.LAMP : null;
	}

	// ---------------------------------------------------------------------------------------- islands without end

	/** @param temple a broken temple with a chest stands on it */
	public record Isle(int x, int y, int z, double radius, boolean temple) {

		/** The one over that column, if any: at most one for each square, never touching the next. */
		static Isle near(int x, int z) {
			Isle isle = ofCell(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
			return isle == null || Math.hypot(x - isle.x, z - isle.z) > isle.radius + 2 ? null : isle;
		}

		public static Isle ofCell(int cx, int cz) {
			if (hash(cx, cz, 30) < 0.35) return null;
			double radius = 8 + 20 * Math.pow(hash(cx, cz, 31), 1.6);
			double room = CELL / 2.0 - radius - 3;
			int x = (int) (cx * CELL + CELL / 2.0 + (hash(cx, cz, 32) * 2 - 1) * room);
			int z = (int) (cz * CELL + CELL / 2.0 + (hash(cx, cz, 33) * 2 - 1) * room);
			if (Math.hypot(x, z) < EDGE + 12 + radius || Math.hypot(x, z - OBSERVATORY_Z) < DOME + 30 + radius) return null;
			return new Isle(x, 46 + (int) (90 * hash(cx, cz, 34)), z, radius, radius > 13 && hash(cx, cz, 35) < 0.4);
		}

		/** Surface at that distance from the middle, before the bumps. */
		private double edge(int px, int pz) {
			return radius * (0.82 + 0.3 * noise(px / 6.0, pz / 6.0, 36));
		}

		Mat at(int px, int py, int pz, double d) {
			double edge = edge(px, pz);
			int up = py - y;
			if (temple) {
				Mat ruin = ruin(px - x, up, pz - z);
				if (ruin != null) return ruin;
			}
			if (d < edge) {
				int depth = -up;
				double thick = (edge - d) * 1.25 + 3 * noise(px / 3.0, pz / 3.0, 37);
				if (up == 0) return Mat.GRASS;
				if (depth > 0 && depth <= thick) {
					if (depth <= 2) return Mat.DIRT;
					return hash(Math.floorDiv(px, 2) * 131 + Math.floorDiv(py, 2), Math.floorDiv(pz, 2), 38) < 0.0005 ? Mat.URU : Mat.ROCK;
				}
			}
			if (up > 0 && up < 12) {
				if (up == 1 && d < edge - 1 && hash(px, pz, 39) < 0.05 && !(temple && d < 9)) return Mat.FLOWER;
				for (int i = 0; i < 3; i++) {
					double angle = hash(x + i, z, 40) * Math.PI * 2, far = radius * (temple ? 0.72 : 0.45);
					int tx = x + (int) (Math.cos(angle) * far), tz = z + (int) (Math.sin(angle) * far);
					if (radius < 10 && i > 0 || Math.hypot(tx - x, tz - z) >= edge(tx, tz)) continue;
					Mat tree = tree(px - tx, up - 1, pz - tz, 4 + i, hash(tx, tz, 41));
					if (tree != null) return tree;
				}
			}
			return Mat.AIR;
		}

		private static Mat ruin(int dx, int up, int dz) {
			int ax = Math.abs(dx), az = Math.abs(dz);
			if (ax > 5 || az > 5 || up < 0) return null;
			if (up == 0) return (ax + az) % 4 == 0 ? Mat.TRIM : Mat.MARBLE;
			if (ax == 4 && (az == 4 || az == 1)) return up <= 2 + (int) (6 * hash(dx, dz, 42)) ? Mat.PILLAR : Mat.AIR;
			return up < 9 ? up == 1 && ax <= 1 && dz == -3 ? Mat.TRIM : Mat.AIR : null;
		}
	}

	/** Where the chest of an island's temple stands, or null. */
	public static int[] chest(Isle isle) {
		return isle == null || !isle.temple ? null : new int[]{isle.x, isle.y + 2, isle.z - 3};
	}

	/** The island whose chest is in that chunk, if any. */
	public static Isle isleIn(int chunkX, int chunkZ) {
		for (int dx = 0; dx <= 15; dx += 15) for (int dz = 0; dz <= 18; dz += 9) {
			Isle isle = Isle.ofCell(Math.floorDiv(chunkX * 16 + dx, CELL), Math.floorDiv(chunkZ * 16 + dz, CELL));
			int[] chest = chest(isle);
			if (chest != null && chest[0] >> 4 == chunkX && chest[2] >> 4 == chunkZ) return isle;
		}
		return null;
	}

	// --------------------------------------------------------------------------------------------------- numbers

	/** 0 to 1, always the same for the same place. */
	static double hash(int x, int z, int salt) {
		long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L;
		h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 29) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 32) & 0xFFFFFF) / (double) 0x1000000;
	}

	/** Smooth, 0 to 1. */
	static double noise(double x, double z, int salt) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		double a = hash(ix, iz, salt), b = hash(ix + 1, iz, salt), c = hash(ix, iz + 1, salt), d = hash(ix + 1, iz + 1, salt);
		return (a + (b - a) * fx) * (1 - fz) + (c + (d - c) * fx) * fz;
	}
}
