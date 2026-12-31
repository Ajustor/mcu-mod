package com.mcumod.phases.phase3.svartalfheim;

import static com.mcumod.phases.phase3.vormir.VormirPlan.blend;
import static com.mcumod.phases.phase3.vormir.VormirPlan.hash;
import static com.mcumod.phases.phase3.vormir.VormirPlan.noise;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands where in the world of the Dark Elves, as a pure function of the coordinates: no game class here, like {@code VormirPlan}.
 * <p>
 * Dunes of ash, blades of basalt that all lean away from one place, and chasms. That place is in the middle: the split stone under
 * which the Aether was hidden ({@link AetherMonolith}). One arrives to the south of it, on the old road that leads there over the rift;
 * two of the long ships ({@link DarkShip}) lie on the way.
 */
public final class SvartalfPlan {

	public enum Mat {
		AIR, BEDROCK, ASH, ASH_GREY, CRUST, ROCK, ROCK_DEEP,
		BASALT, BASALT_DARK, PAVING, PAVING_WORN, INLAY, LAMP,
		STONE, BRICK, BRICK_WORN, SIGN, RAW, OBSIDIAN, VEIN, LIGHT, HEART,
		FLOOR, TILE, STEP, SLAB, CANDLES, CLOTH, ALTAR,
		HULL, HULL_WORN, SEAM, EDGE, FRAME, DECK, POD, WINDOW, SHIP_LAMP, GLIM;

		/** One walks through it. */
		boolean open() {
			return this == AIR || this == LIGHT || this == HEART || this == CANDLES || this == CLOTH;
		}
	}

	/** Where one stands: where one arrives, on the road, and all around the monolith. */
	public static final int GROUND = 64;
	public static final int LOWEST = 16, HIGHEST = 150;
	public static final int ARRIVAL_X = 0, ARRIVAL_Z = 150;
	/** Around the monolith, which is at 0, 0: flat as far as that. */
	public static final int PLACE = 62;
	/** On the side one comes from, between the road and the stone: a circle flat and empty, wide enough for a fight. */
	public static final int FIELD_X = 0, FIELD_Z = 36, FIELD = 24;
	/** Nothing hangs over it lower than that. */
	static final int FIELD_HIGH = 20;

	private static final int PAD = 11, BLADES = 30, FAR = 260;

	/** Thrown there when the sky fell: the two that one may go into, and small ones that carried nobody. */
	static final List<DarkShip> SHIPS;

	static {
		List<DarkShip> all = new ArrayList<>(DarkShip.LONG);
		all.add(DarkShip.SWORD);
		all.add(DarkShip.small(-52, GROUND + 6, 104, 210, 52, 14));
		all.add(DarkShip.small(40, GROUND + 3, 122, -40, 28, -30));
		all.add(DarkShip.small(-104, GROUND + 9, -8, 150, 66, 20));
		SHIPS = List.copyOf(all);
	}

	private SvartalfPlan() {
	}

	// ------------------------------------------------------------------ chasms

	/** Half as wide as the rift is, and as deep in its middle. */
	private static final double RIFT = 88, RIFT_HALF = 10, RIFT_DEEP = 34, RIFT_ENDS = 104;
	private static final int BRIDGE = 4;

	/** 0 where it is deepest, 1 where it ends: the ground comes back up on the way, so that one can always walk out. */
	private static double along(double x, double z) {
		return Math.abs(Math.toDegrees(Math.atan2(x, z))) / RIFT_ENDS;
	}

	private static double cut(double inside, double deep) {
		return inside <= 0 ? 0 : Math.min(deep, inside * 5.5);
	}

	/** How much of the ground is missing there: around the place, on the side one comes from. */
	private static double rift(int x, int z) {
		double r = Math.hypot(x, z), t = along(x, z);
		if (t >= 1 || Math.abs(r - RIFT) > RIFT_HALF + 5) return 0;
		double narrow = Math.min(1, (1 - t) * 4), wander = 5 * (noise(Math.toDegrees(Math.atan2(x, z)) / 9, 3.5, 10) - 0.5);
		double inside = RIFT_HALF * (0.45 + 0.55 * narrow) - Math.abs(r - RIFT - wander) - 1.6 * noise(x / 3.0, z / 3.0, 11);
		return cut(inside, RIFT_DEEP * (1 - t * t) - 2 * noise(x / 7.0, z / 7.0, 12));
	}

	/** One of those of the desert: a straight tear, deepest in its middle. */
	record Chasm(double x, double z, double way, double half, double wide, double deep) {

		static Chasm in(int cx, int cz) {
			if (hash(cx, cz, 13) > 0.72) return null;
			double x = (cx + 0.3 + 0.4 * hash(cx, cz, 14)) * FAR, z = (cz + 0.3 + 0.4 * hash(cx, cz, 15)) * FAR, half = 46 + 40 * hash(cx, cz, 16);
			if (!lonely(x, z, half + 30)) return null;
			return new Chasm(x, z, Math.PI * hash(cx, cz, 17), half, 7 + 6 * hash(cx, cz, 18), 16 + 18 * hash(cx, cz, 19));
		}

		double cut(int bx, int bz) {
			double dx = bx - x, dz = bz - z, a = dx * Math.cos(way) + dz * Math.sin(way), b = dz * Math.cos(way) - dx * Math.sin(way), t = Math.abs(a) / half;
			if (t >= 1 || Math.abs(b) > wide + 6) return 0;
			double inside = wide * (0.5 + 0.5 * Math.min(1, (1 - t) * 3)) - Math.abs(b - 5 * (noise(a / 16, x, 10) - 0.5)) - 1.6 * noise(bx / 3.0, bz / 3.0, 11);
			return SvartalfPlan.cut(inside, deep * (1 - t * t));
		}
	}

	/** Far enough from where one arrives, from the monolith and from the ships. */
	private static boolean lonely(double x, double z, double reach) {
		if (Math.hypot(x, z) < RIFT + 16 + reach || Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z) < 40 + reach) return false;
		for (DarkShip one : SHIPS) if (one.away(x, z) < 14 + reach) return false;
		return true;
	}

	// ------------------------------------------------------------------ blades

	/** A slab of basalt torn up and left leaning, away from where it happened. */
	private record Blade(double x, double z, double base, double tall, double wide, double thick, double ox, double oz, double lean, int seed) {

		static Blade in(int cx, int cz) {
			double x = (cx + 0.15 + 0.7 * hash(cx, cz, 21)) * BLADES, z = (cz + 0.15 + 0.7 * hash(cx, cz, 22)) * BLADES, r = Math.hypot(x, z);
			double thickets = noise(x / 95, z / 95, 23), near = Math.clamp(1 - (r - 60) / 150, 0, 1);
			if (hash(cx, cz, 24) > 0.18 + 0.75 * Math.max(0, thickets - 0.35) + 0.25 * near) return null;
			double size = hash(cx, cz, 25), tall = 5 + 27 * size * size;
			if (r < PLACE + 6 || Math.abs(x) < 13 && z > 0 && z < ARRIVAL_Z + 26 || Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z) < 30) return null;
			if (Math.abs(r - RIFT) < 18 && along(x, z) < 1.05) return null;
			for (DarkShip one : SHIPS) if (one.away(x, z) < 12) return null;
			double turn = 0.5 * (hash(cx, cz, 26) - 0.5), ox = (x * Math.cos(turn) - z * Math.sin(turn)) / r, oz = (z * Math.cos(turn) + x * Math.sin(turn)) / r;
			return new Blade(x, z, floor((int) x, (int) z), tall, 2.5 + tall * (0.14 + 0.16 * hash(cx, cz, 27)), 1.1 + tall * 0.06, ox, oz, 0.22 + 0.3 * hash(cx, cz, 28), cx * 131 + cz);
		}

		boolean near(int bx, int bz) {
			double dx = bx - x, dz = bz - z;
			return dx * ox + dz * oz > -thick - 3 && dx * ox + dz * oz < thick + 2 + tall * lean && Math.abs(dz * ox - dx * oz) < wide + 1;
		}

		Mat at(int bx, int by, int bz) {
			double up = by - base, dx = bx - x, dz = bz - z;
			if (up < -4) return null;
			double out = dx * ox + dz * oz - Math.max(0, up) * lean, side = dz * ox - dx * oz;
			// Broken along steps, one corner higher than the other.
			double top = tall - 3.2 * hash((int) Math.floor(side / 2 + 50), seed, 29) - Math.abs(side - wide * 0.35) * 1.15;
			if (up > top || Math.abs(side) > wide || Math.abs(out) > thick * (1 - 0.55 * Math.max(0, up) / tall)) return null;
			return Math.floorMod((int) Math.floor(side), 3) == 0 || hash(bx * 31 + by, bz, 30) < 0.12 ? Mat.BASALT_DARK : Mat.BASALT;
		}
	}

	// ------------------------------------------------------------------ the road

	/** Pairs of thin stones on both sides of it: the last ones have the red in them. */
	private static final int STONES_FROM = 66, STONES = 5, STONES_APART = 15;

	private static Mat road(int x, int y, int z) {
		int side = Math.abs(x), up = y - GROUND;
		if (z < FIELD_Z + FIELD || z > ARRIVAL_Z) return null;
		for (int i = 0; i < STONES; i++) {
			int at = STONES_FROM + i * STONES_APART + (i > 0 ? 8 : 0); // none on the bridge
			if (Math.abs(z - at) > 1 || up < -2) continue;
			double tall = 13 - i * 1.6 - (hash(x > 0 ? 1 : 0, i, 31) < 0.35 ? 5 : 0), in = 8 - Math.max(0, up) * 0.16;
			if (side < in - 0.6 || side > in + 1.4 || up > tall - Math.abs(z - at) * 1.5 - (side > in + 0.4 ? 1.5 : 0)) continue;
			return i < 3 && z == at && up > 2 && up < tall - 3 && side < in + 0.4 ? Mat.VEIN : up % 5 == 4 ? Mat.SIGN : Mat.STONE;
		}
		if (up != -1 || side > 3) return null;
		return side == 3 ? hash(x, z, 32) < 0.45 ? Mat.INLAY : null : noise(x / 3.0, z / 4.0, 33) > 0.66 ? null : hash(x, z, 34) < 0.3 ? Mat.PAVING_WORN : Mat.PAVING;
	}

	/** What did not fall: basalt, thick at both ends, over the deepest of the rift. */
	private static Mat bridge(int x, int y, int z) {
		int side = Math.abs(x);
		if (side > BRIDGE + 1 || Math.abs(z - RIFT) > RIFT_HALF + 6 || y >= GROUND) return null;
		double away = Math.abs(z - RIFT) / (RIFT_HALF + 4), under = 2.5 + 11 * away * away + 2.5 * noise(x / 2.0, z / 2.5, 35) - (side > BRIDGE - 1 ? 1.5 : 0);
		if (GROUND - y > under || side == BRIDGE + 1 && hash(x, z, 36) < 0.5) return null;
		return hash(x * 31 + y, z, 37) < 0.3 ? Mat.BASALT_DARK : Mat.BASALT;
	}

	/** Where the Bifrost comes down: a ring in the ground, stones that keep the wind off, and two lanterns somebody lights. */
	private static Mat arrival(int x, int y, int z) {
		double dx = x - ARRIVAL_X, dz = z - ARRIVAL_Z, r = Math.hypot(dx, dz);
		if (r > PAD + 1) return null;
		int up = y - GROUND;
		if (up == -1) return r > 5.4 && r < 6.6 || r < 1.2 ? Mat.INLAY : r < 5.4 ? Mat.PAVING : noise(x / 3.0, z / 3.0, 38) > 0.5 ? null : Mat.PAVING_WORN;
		if (up < 0) return null;
		// Open to the north, where one goes.
		for (int i = -2; i <= 2; i++) {
			double a = Math.toRadians(90 + i * 47), sx = Math.cos(a) * 9.5, sz = Math.sin(a) * 9.5;
			if (Math.abs(dx - sx) < 1 && Math.abs(dz - sz) < 1 && up < 3 + Math.abs(i) % 2 * 2 - (hash(x, z, 39) < 0.4 ? 1 : 0)) return Mat.STONE;
		}
		if (Math.abs(x) == 7 && z == ARRIVAL_Z - 7) return up == 0 ? Mat.SIGN : up == 1 ? Mat.LAMP : null;
		return null;
	}

	// ------------------------------------------------------------------ what hangs in the air

	/** A piece of ground that went up with the stone and stayed there. */
	private record Rock(double x, double y, double z, double wide, double high, int seed) {

		Mat at(int bx, int by, int bz) {
			double dx = (bx - x) / wide, dy = (by - y) / high, dz = (bz - z) / wide;
			// Flat above, pointed below.
			double bulge = dy > 0 ? dx * dx + dz * dz + dy * dy * 6 : dx * dx + dz * dz + Math.abs(dy) * 1.15;
			double skin = 0.72 + 0.5 * noise((bx + by * 0.7) / 2.6 + seed, (bz - by * 0.6) / 2.6, 40);
			if (bulge > skin) return null;
			return dy > 0.12 && bulge < skin - 0.1 ? Mat.CRUST : Math.abs(noise((bx + by) / 3.0 + seed, (bz + by) / 3.0, 41) - 0.5) < 0.05 ? Mat.VEIN : hash(bx * 31 + by, bz, 42) < 0.4 ? Mat.RAW : Mat.BASALT_DARK;
		}
	}

	private static final List<Rock> ROCKS = List.of(new Rock(-34, GROUND + 30, 14, 6, 9, 1), new Rock(-27, GROUND + 47, -20, 4.5, 7, 2), new Rock(33, GROUND + 26, -14, 5.5, 8, 3), new Rock(37, GROUND + 42, 12, 4, 6, 4),
			new Rock(-46, GROUND + 38, -12, 3, 5, 5), new Rock(24, GROUND + 58, -24, 3.5, 5, 6), new Rock(-14, GROUND + 66, 12, 3, 5, 7), new Rock(48, GROUND + 33, -30, 3, 4.5, 8));

	// ------------------------------------------------------------------ all of it

	/** One column, worked out once. */
	public static final class Column {
		private final int x, z, top;
		private final double height, middle, dug;
		private final boolean monolith, bottom;
		private final List<DarkShip> ships = new ArrayList<>(2);
		private final List<Blade> blades = new ArrayList<>(2);
		private final List<Rock> rocks = new ArrayList<>(1);

		private Column(int x, int z) {
			this.x = x;
			this.z = z;
			middle = Math.hypot(x, z);
			monolith = middle < AetherMonolith.REACH;
			dug = missing(x, z);
			bottom = dug > 1.5 && Math.abs(missing(x + 1, z) - dug) < 1.6 && Math.abs(missing(x, z + 1) - dug) < 1.6;
			height = floor(x, z) - dug;
			double high = Math.max(height, middle < PLACE + 4 || Math.abs(x) < 12 && z > 0 && z < ARRIVAL_Z + PAD || Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z) < PAD + 2 ? GROUND + 18 : 0);
			if (monolith) high = Math.max(high, AetherMonolith.TOP);
			ships(x, z, ships);
			for (DarkShip one : ships) high = Math.max(high, one.top());
			for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
				Blade one = Blade.in(Math.floorDiv(x, BLADES) + i, Math.floorDiv(z, BLADES) + j);
				if (one == null || !one.near(x, z)) continue;
				blades.add(one);
				high = Math.max(high, one.base + one.tall);
			}
			for (Rock one : ROCKS) if (Math.hypot(x - one.x, z - one.z) < one.wide * 1.15) {
				rocks.add(one);
				high = Math.max(high, one.y + one.high);
			}
			top = Math.min(HIGHEST, (int) Math.ceil(high));
		}

		/** Nothing above it. */
		public int top() {
			return top;
		}

		public Mat at(int y) {
			if (y <= LOWEST) return Mat.BEDROCK;
			if (y > top) return Mat.AIR;
			if (monolith) {
				Mat mat = AetherMonolith.at(x, y, z);
				if (mat != null) return mat;
			}
			for (DarkShip one : ships) {
				Mat mat = one.at(x, y, z);
				if (mat != null) return mat;
			}
			Mat built = arrival(x, y, z);
			if (built == null) built = road(x, y, z);
			if (built == null) built = bridge(x, y, z);
			if (built != null) return built;
			if (y < height) return ground(y);
			for (Blade one : blades) {
				Mat mat = one.at(x, y, z);
				if (mat != null) return mat;
			}
			for (Rock one : rocks) {
				Mat mat = one.at(x, y, z);
				if (mat != null) return mat;
			}
			return Mat.AIR;
		}

		private Mat ground(int y) {
			double deep = height - y;
			if (dug > 1.5) { // the walls of a chasm show what the land is made of
				if (deep <= 1 && glows(x, y, z, dug)) return Mat.VEIN;
				if (deep <= 1.5 && bottom) return noise(x / 5.0, z / 5.0, 44) < 0.62 ? Mat.ASH : Mat.CRUST;
				int layer = Math.floorMod(y + (int) (5 * noise(x / 26.0, z / 26.0, 43)), 11);
				return layer < 2 ? Mat.CRUST : layer < 6 ? Mat.BASALT_DARK : layer < 8 ? Mat.BASALT : Mat.ROCK;
			}
			if (middle < PLACE + 4) {
				Mat mat = deep <= 1 ? AetherMonolith.around(x, z) : deep <= 3 ? Mat.RAW : null;
				if (mat != null) return mat;
			}
			// Swept by the wind, always from the same side: grey on what it hits, black in what it leaves alone.
			if (deep <= 3) {
				double swept = noise((x + z * 0.35) / 15.0, (z - x * 0.2) / 5.0, 45) * 0.55 + noise(x / 60.0, z / 60.0, 46) * 0.45 + (height - GROUND) * 0.012 + (hash(x, z, 47) - 0.5) * 0.12;
				return swept > 0.68 && noise(x / 6.0, z / 4.0, 48) > 0.62 ? Mat.CRUST : swept > 0.44 ? Mat.ASH_GREY : Mat.ASH;
			}
			return deep <= 7 ? Mat.ROCK : Mat.ROCK_DEEP;
		}
	}

	public static Column column(int x, int z) {
		return new Column(x, z);
	}

	/** What one sees down there, the nearer to the monolith the more. */
	private static boolean glows(int x, int y, int z, double dug) {
		if (dug < 8 || Math.abs(Math.hypot(x, z) - RIFT) > RIFT_HALF + 6) return false;
		return Math.abs(noise((x + y * 0.8) / 9.0, (z - y * 0.8) / 9.0, 49) - 0.5) < 0.035;
	}

	/** All that may stand in that column. */
	private static void ships(int x, int z, List<DarkShip> into) {
		for (DarkShip one : SHIPS) if (one.near(x, z)) into.add(one);
		int cx = Math.floorDiv(x, FAR), cz = Math.floorDiv(z, FAR);
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			DarkShip one = lost(cx + i, cz + j);
			if (one != null && one.near(x, z)) into.add(one);
		}
	}

	/** Another one, somewhere in the desert, too small to go into. */
	private static DarkShip lost(int cx, int cz) {
		double x = (cx + 0.2 + 0.6 * hash(cx, cz, 51)) * FAR, z = (cz + 0.2 + 0.6 * hash(cx, cz, 52)) * FAR;
		if (hash(cx, cz, 53) < 0.4 || Math.hypot(x, z) < 210 || Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z) < 120) return null;
		return DarkShip.small(x, GROUND + 4 + 6 * hash(cx, cz, 54), z, 360 * hash(cx, cz, 55), 15 + 60 * hash(cx, cz, 56), 60 * hash(cx, cz, 57) - 30);
	}

	private static double missing(int x, int z) {
		double all = rift(x, z);
		int cx = Math.floorDiv(x, FAR), cz = Math.floorDiv(z, FAR);
		for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
			Chasm one = Chasm.in(cx + i, cz + j);
			if (one != null) all = Math.max(all, one.cut(x, z));
		}
		return all;
	}

	/** The land as if nothing had torn it: one stands on the first block that is not under it. */
	static double floor(int x, int z) {
		double r = Math.hypot(x, z);
		// Long crests across the wind, steep on one side only.
		double wave = noise((x + z * 0.35) / 58.0 + 0.8 * noise(z / 45.0, x / 80.0, 1), (z - x * 0.2) / 31.0, 2);
		double h = GROUND - 4 + 13 * Math.pow(wave, 1.5) + 1.5 * noise(x / 11.0, z / 7.0, 3);
		double far = Math.clamp((r - 240) / 110, 0, 1);
		if (far > 0) { // black ranges at the edge of what one sees
			double bent = noise(x / 70.0, z / 70.0, 6), ridge = 1 - Math.abs(2 * noise((x + z * 0.35) / 190.0 + 0.5 * bent, (z - x * 0.2) / 62.0 + 0.6 * bent, 4) - 1), peak = Math.max(0, ridge - 0.7) / 0.3;
			h += far * 42 * peak * (0.45 + 0.75 * noise(x / 17.0, z / 17.0, 5)) * Math.clamp(noise(x / 150.0, z / 150.0, 7) * 3 - 0.8, 0, 1);
		}
		for (DarkShip one : SHIPS) if (one.inside()) h = blend(h, GROUND, one.away(x, z), 13, 34);
		h = blend(h, GROUND, r, PLACE + 1, PLACE + 24);
		h = blend(h, GROUND, Math.hypot(x - ARRIVAL_X, z - ARRIVAL_Z), PAD + 6, PAD + 26);
		return z > 0 && z < ARRIVAL_Z ? blend(h, GROUND, Math.abs(x), 9, 22) : h;
	}
}
