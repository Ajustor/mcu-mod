package com.mcumod.phases.phase3.svartalfheim;

import static com.mcumod.phases.phase3.vormir.VormirPlan.hash;
import static com.mcumod.phases.phase3.vormir.VormirPlan.noise;

import com.mcumod.phases.phase3.svartalfheim.SvartalfPlan.Mat;
import java.util.List;

/**
 * One of the long black ships of the Dark Elves, or a piece of one: a hull like the blade of a sword, sharp on both sides, with two
 * more blades along its stern. No game class here.
 *
 * @param x     its nose
 * @param kind  what is in it
 * @param from  how far from its nose it begins and ends: elsewhere it broke
 * @param f     towards its stern; {@code r} to its right, {@code u} to what was its top
 */
record DarkShip(double x, double y, double z, Kind kind, double from, double to, double[] f, double[] r, double[] u) {

	enum Kind {
		/** Lying: one walks along it. Standing: one climbs it. */
		LONG(108, 9.5, 8.5), SWORD(112, 8.5, 7.5), SMALL(30, 2.7, 2);

		final double length, wide, high;

		Kind(double length, double wide, double high) {
			this.length = length;
			this.wide = wide;
			this.high = high;
		}
	}

	private static final int GROUND = SvartalfPlan.GROUND;
	/** How far apart its frames are, and its walls with a door. */
	private static final int FRAMES = 7, WALLS = 14;
	private static final double DECK = -2.6, INNER = 0.74;

	/** It broke in two when it came down. Its nose is in the ash, its stern a little further, turned another way. */
	static final List<DarkShip> LONG = List.of(of(Kind.LONG, -60, GROUND - 1.2, 152, 200, 3, 7, 13, 50), of(Kind.LONG, -67, GROUND + 1.1, 161, 214, 0.6, -9, 58, 108));
	/** It came down straight, nose first. */
	static final DarkShip SWORD = of(Kind.SWORD, 116, GROUND - 49, 22, 160, 83, 0, 6, 112);

	/** @param heading where its stern is, in degrees; {@code rise} how much higher than its nose; {@code roll} on its side */
	private static DarkShip of(Kind kind, double x, double y, double z, double heading, double rise, double roll, double from, double to) {
		double h = Math.toRadians(heading), p = Math.toRadians(rise), q = Math.toRadians(roll);
		double[] f = {Math.cos(p) * Math.cos(h), Math.sin(p), Math.cos(p) * Math.sin(h)}, r0 = {-Math.sin(h), 0, Math.cos(h)}, u0 = {-Math.sin(p) * Math.cos(h), Math.cos(p), -Math.sin(p) * Math.sin(h)};
		double[] r = new double[3], u = new double[3];
		for (int i = 0; i < 3; i++) {
			r[i] = r0[i] * Math.cos(q) + u0[i] * Math.sin(q);
			u[i] = u0[i] * Math.cos(q) - r0[i] * Math.sin(q);
		}
		return new DarkShip(x, y, z, kind, from, to, f, r, u);
	}

	/** One that carried a single warrior, where its middle meets the ash. */
	static DarkShip small(double x, double y, double z, double heading, double rise, double roll) {
		DarkShip one = of(Kind.SMALL, 0, 0, 0, heading, rise, roll, 0, Kind.SMALL.length);
		double half = Kind.SMALL.length * 0.55;
		return new DarkShip(x - one.f[0] * half, y - one.f[1] * half, z - one.f[2] * half, Kind.SMALL, 0, Kind.SMALL.length, one.f, one.r, one.u);
	}

	/** One may go into it. */
	boolean inside() {
		return kind != Kind.SMALL;
	}

	/** Low lights that still burn, against the walls between two of the great lamps, on one side then the other; at the foot and in the room at the top of the one that stands. */
	private boolean glimmers(int by, double a, double b, double c, double m) {
		if (kind == Kind.SWORD) return (by == GROUND || by == GROUND + CLIMB + 1) && Math.abs(Math.abs(b) - 3.6) < 0.55 && Math.abs(c - 2.6) < 0.55;
		int frame = (int) Math.floor(a / FRAMES);
		return c < DECK + 1.2 && frame % 2 == 0 && Math.abs(a % FRAMES - 3.5) < 0.6 && b * (frame % 4 == 0 ? 1 : -1) > 0 && m > INNER - 0.5 && Math.abs(Math.abs(b) - 3.1) < 0.6;
	}

	/** From the line between its two ends, seen from above. */
	double away(double bx, double bz) {
		double ax = x + f[0] * from, az = z + f[2] * from, dx = f[0] * (to - from), dz = f[2] * (to - from), t = Math.clamp(((bx - ax) * dx + (bz - az) * dz) / Math.max(1e-6, dx * dx + dz * dz), 0, 1);
		return Math.hypot(bx - ax - dx * t, bz - az - dz * t);
	}

	boolean near(int bx, int bz) {
		return away(bx, bz) < kind.wide * 2 + 6;
	}

	int top() {
		return (int) Math.ceil(Math.max(y + f[1] * from, y + f[1] * to * 1.12) + (1 - Math.abs(f[1])) * kind.high * 2.4 + 4);
	}

	/** How much of its full width it has there: a long point, and a stern a little narrower. */
	private double full(double a) {
		double t = a / kind.length;
		return t < 0 || t > 1 ? 0 : t < 0.52 ? Math.pow(t / 0.52, 0.72) : t < 0.86 ? 1 : 1 - (t - 0.86) * 1.6;
	}

	/** Null outside of it. */
	Mat at(int bx, int by, int bz) {
		double dx = bx - x, dy = by - y, dz = bz - z;
		double a = dx * f[0] + dy * f[1] + dz * f[2], b = dx * r[0] + dy * r[1] + dz * r[2], c = dx * u[0] + dy * u[1] + dz * u[2];
		double ragged = kind == Kind.SMALL ? 0 : 5 * noise(b / 2.5 + 9, c / 2.5 + from, 61);
		boolean here = a > from + (from > 0 ? ragged : 0) && a < to - (to < kind.length ? ragged : 0);
		double full = full(a), wide = kind.wide * full, high = kind.high * full;
		if (here && full > 0) {
			double m = Math.pow(Math.abs(b) / wide, 1.35) + Math.pow(Math.abs(c) / high, 1.35);
			if (m <= 1) {
				Mat in = kind == Kind.SMALL ? null : kind == Kind.LONG ? along(a, b, c, m) : around(by, a, b, c, m);
				if (in == Mat.AIR && glimmers(by, a, b, c, m) && at(bx, by - 1, bz) == Mat.DECK) return Mat.GLIM;
				if (in != null) return in;
				return skin(a, b, c, bx, by, bz, m);
			}
			// A fin along what was its back.
			double t = a / kind.length, fin = t > 0.5 ? (t - 0.5) * kind.high * 2.2 : 0;
			if (c > 0 && Math.abs(b) < 0.75 && c < high + fin && t < 0.97) return c > high + fin - 1.2 ? Mat.EDGE : Mat.HULL;
		}
		return blades(a, Math.abs(b), c, bx + by, bz);
	}

	/** The two along the stern, longer than it is, and what holds them. */
	private Mat blades(double a, double side, double c, int p, int q) {
		double t = a / kind.length, s = kind.length / 110;
		if (a < Math.max(from, kind.length * 0.44) || a > Math.min(kind.length * 1.12, to < kind.length ? to : 999)) return null;
		double out = kind.wide + 1.2 + 4.2 * s, mid = Math.clamp(1 - Math.abs(t - 0.8) / 0.34, 0, 1), tall = kind.high * 0.95 * Math.pow(mid, 0.7);
		if (Math.abs(side - out) < 0.5 + 0.5 * s && Math.abs(c) < tall) {
			if (hash((int) Math.floor(a / 5), (int) Math.floor(c / 3) + (int) (from), 62) < 0.1 && kind != Kind.SMALL) return null;
			return Math.abs(c) > tall - 1.1 ? Mat.EDGE : Math.floorMod((int) a, 8) == 0 ? Mat.SEAM : Mat.HULL;
		}
		double step = kind == Kind.SMALL ? 7 : 13;
		boolean strut = Math.abs(a % step - step / 2) < 0.5 + 0.6 * s && Math.abs(c) < 0.6 + 0.7 * s && side < out && side > kind.wide * full(a) * 0.9;
		return strut && t < 1 ? Mat.FRAME : null;
	}

	private Mat skin(double a, double b, double c, int bx, int by, int bz, double m) {
		if (kind != Kind.SMALL && noise(a / 5 + 40, (b + c) / 3.5, 63) > 0.87 && c > 0) return Mat.AIR; // holed when it came down
		if (Math.abs(b) > kind.wide * full(a) * 0.86 || kind == Kind.SMALL && Math.abs(c) < 0.6 && m > 0.6) return Mat.EDGE;
		if (Math.floorMod((int) Math.floor(a), FRAMES) == 0) return Mat.SEAM;
		boolean worn = noise((bx + by) / 4.0, (bz - by) / 4.0, 64) > 0.66;
		if (kind != Kind.SMALL && m < INNER + 0.13) return worn ? Mat.HULL_WORN : Mat.SEAM; // lined: black on black, one would see nothing in there
		return worn ? Mat.HULL_WORN : Mat.HULL;
	}

	/** Lying: a passage from one end to the other, cabins between the walls, those who slept there behind dark glass. Null in its skin. */
	private Mat along(double a, double b, double c, double m) {
		if (a < 17 || a > 103 || m > INNER) return null;
		if (c < DECK) return c > DECK - 1.3 || m > INNER - 0.1 ? Mat.DECK : Mat.FRAME;
		double up = c - DECK, side = Math.abs(b);
		int frame = (int) Math.floor(a / FRAMES);
		if (Math.floorMod((int) Math.floor(a), WALLS) == 0) return side < 1.8 && up < 3.8 ? Mat.AIR : up > 3.8 && up < 5 && side < 1.8 ? Mat.SIGN : Mat.FRAME;
		if (m > INNER - 0.11 && Math.abs(a % FRAMES - 3.5) > 2.6) return Mat.FRAME;
		if (m > INNER - 0.12 && up > 4.4 && side < 2.2 && frame % 2 == 1 && Math.abs(a % FRAMES - 3.5) < 1) return Mat.SHIP_LAMP;
		// The sleepers, on both sides of the stern.
		if (a > 58 && a < 86 && side > 4 && up < 3.2 && Math.abs(a % FRAMES - 3.5) < 2.1) {
			boolean opened = hash(frame, b > 0 ? 1 : 0, 65) < 0.35;
			return side < 5 ? opened ? Mat.AIR : Mat.POD : opened ? Mat.AIR : Mat.FRAME;
		}
		return Mat.AIR;
	}

	/** Standing: stairs that turn around a shaft, a block higher each time; at the top a room, open to the sky. */
	private static final int TURN = 12, CLIMB = 46;

	private Mat around(int by, double a, double b, double c, double m) {
		int up = by - GROUND;
		if (up < -3 || up > CLIMB + 11) return null;
		if (up < 0) return m < INNER ? Mat.DECK : null;
		// Where the hull burst, on the side of the road.
		double door = Math.pow((b + kind.wide * full(a)) / 5.5, 2) + Math.pow(c / 2.6, 2) + Math.pow((up - 1) / 3.6, 2);
		if (door < 1 && m > 0.12) return Mat.AIR;
		if (m > INNER) return up > CLIMB && noise(b / 3, c / 3 + up * 0.2, 66) > 0.5 + (CLIMB + 8 - up) * 0.03 ? Mat.AIR : c > 0 && Math.abs(b) < 1 && up > 3 && Math.floorMod(up, TURN) < 3 && m < 0.95 ? Mat.WINDOW : m > 0.95 || Math.abs(b) >= 1 || up <= 3 || Math.floorMod(up, TURN) >= 3 ? null : Mat.WINDOW;
		if (Math.hypot(b, c) < 1.3 && up <= CLIMB) return Math.floorMod(up, 7) == 4 ? Mat.SHIP_LAMP : Mat.FRAME;
		int step = (int) Math.floor((Math.toDegrees(Math.atan2(c, b)) + 180) / 360 * TURN) % TURN;
		if (up == CLIMB) return Math.floorMod(CLIMB - step, TURN) <= 0 || Math.floorMod(CLIMB - step, TURN) > 3 ? Mat.DECK : Mat.AIR;
		return up < CLIMB && Math.floorMod(up, TURN) == step ? Mat.DECK : Mat.AIR;
	}

	/** Where the chests of the two great ones stand: x, y, z. */
	static List<int[]> chests() {
		return List.of(LONG.get(0).standing(20.5, 0), LONG.get(1).standing(78, 0.5), LONG.get(1).standing(100, 0), SWORD.above(2.6, 0.5));
	}

	/** On the deck, that far from the nose and to that side. */
	private int[] standing(double a, double b) {
		int bx = (int) Math.round(x + f[0] * a + r[0] * b + u[0] * DECK), bz = (int) Math.round(z + f[2] * a + r[2] * b + u[2] * DECK), high = (int) Math.round(y + f[1] * a + r[1] * b + u[1] * DECK);
		for (int by = high - 3; by < high + 5; by++) if (at(bx, by, bz) == Mat.AIR && at(bx, by - 1, bz) != null && at(bx, by - 1, bz) != Mat.AIR) return new int[] {bx, by, bz};
		throw new IllegalStateException("no deck at " + a + " " + b);
	}

	/** In the room at the top. */
	private int[] above(double b, double c) {
		double a = (GROUND + CLIMB + 1 - y) / f[1];
		int bx = (int) Math.round(x + f[0] * a + r[0] * b + u[0] * c), bz = (int) Math.round(z + f[2] * a + r[2] * b + u[2] * c);
		return new int[] {bx, GROUND + CLIMB + 1, bz};
	}
}
