package com.mcumod.phases.phase3.nidavellir;

/**
 * What stands where in Nidavellir, as a pure function of the coordinates, like {@code AsgardPlan}: no game class here.
 * <p>
 * A dying star in the middle. Around it the great ring the dwarves lived on, two slender rings leaning across it, and to the
 * south the forge, whose iris looks straight into the star. Further out, frozen rocks.
 */
public final class NidavellirPlan {

	/** What a block is made of; the generator gives each its block. */
	public enum Mat {
		AIR, STAR, CRUST, STEEL, DARK, RIB, GRATE, LAMP, EMBER, GLASS, ROCK, ICE, URU, LAVA, ANVIL, FURNACE, BRICK, CHAIN, CRUCIBLE, IRIS, HANDLE, CHEST
	}

	/** Middle of the star. */
	public static final int STAR_Y = 128, STAR = 34;
	/** Where one walks: the first free block above the ring. */
	public static final int GROUND = 124;
	/** Middle line of the great ring, and half its width. */
	public static final int RING = 120, HALF = 15;
	/** Middle of the forge, on the ring. */
	public static final int FORGE_Z = RING;
	/** Plane of the iris, and its radius; its middle is as high as the star's. */
	public static final int IRIS_Z = RING - HALF - 2, IRIS = 9;
	/** Where the Uru melts. */
	public static final int CRUCIBLE_Z = RING - 6;
	/** The two handles of the iris, left and right, in the full light of the star. */
	public static final int HANDLE_X = 3, HANDLE_Z = IRIS_Z + 4;
	/** Where the dwarves kept their treasure. */
	public static final int CHEST_X = -8, CHEST_Z = FORGE_Z + 9;
	public static final int LOWEST = 16, HIGHEST = 240;
	private static final int CELL = 72, HALL = 14;
	/** Beyond, only rocks. */
	private static final int REACH = 170;

	private NidavellirPlan() {
	}

	public static Mat at(int x, int y, int z) {
		double r = Math.sqrt((double) x * x + (double) z * z);
		if (r > REACH) return rock(x, y, z);
		Mat star = star(x, y, z, r);
		if (star != null) return star;
		if (z > 0 && Math.abs(x) <= HALL + 4 && z > IRIS_Z - 4) {
			Mat forge = forge(x, y, z);
			if (forge != null) return forge;
		}
		Mat ring = ring(x, y, z, r);
		if (ring != null) return ring;
		// The light must reach the iris: nothing may stand in its way.
		if (z > 0 && Math.hypot(x, y - STAR_Y) < IRIS + 2) return Mat.AIR;
		Mat slender = slender(x, y, z, 84, 0.62, 0.4, 2.6);
		return slender != null ? slender : orAir(slender(x, y, z, 62, -0.95, 1.9, 2.1));
	}

	private static Mat orAir(Mat mat) {
		return mat == null ? Mat.AIR : mat;
	}

	/** A heart of light under a cracked crust. */
	private static Mat star(int x, int y, int z, double r) {
		double d = Math.sqrt(r * r + (y - STAR_Y) * (y - STAR_Y));
		if (d > STAR + 1.5) return null;
		if (d < STAR - 3) return d < STAR - 5 ? Mat.AIR : Mat.STAR; // hollow: nobody sees it, and light is cheaper
		double crack = noise(x / 5.0 + y / 7.0, z / 5.0 - y / 6.0, 1);
		boolean mouth = z > 0 && Math.hypot(x, y - STAR_Y) < IRIS;
		if (d <= STAR - 0.5) return Mat.STAR;
		return mouth || Math.abs(crack - 0.5) < 0.13 ? null : Mat.CRUST;
	}

	/** The great ring: a deck with parapets, a dark hull below, ribs all along, lamps that still burn here and there. */
	private static Mat ring(int x, int y, int z, double r) {
		double off = r - RING;
		double side = Math.abs(off);
		if (side > HALF + 2) return null;
		int up = y - GROUND;
		double angle = Math.atan2(z, x) * 180 / Math.PI;
		double turn = angle / 7.5;
		double toRib = Math.abs(turn - Math.rint(turn)) * 7.5 * Math.PI / 180 * r;
		boolean rib = toRib < 1.3;
		if (broken(angle, up, off)) return null;
		if (up == -1) return side > HALF ? rib ? Mat.RIB : null : side > HALF - 1 ? Mat.RIB : side < 1.2 ? Mat.GRATE : rib ? Mat.DARK : Mat.STEEL;
		if (up < -1) {
			if (up < -16) return null;
			double hull = (HALF + 1.5) * Math.sqrt(Math.max(0, 1 - Math.pow((up + 1) / 15.0, 2)));
			if (side > hull + (rib ? 1.2 : 0)) return null;
			if (side > hull - 1.4 || up > -3) return rib ? Mat.RIB : (int) Math.floor(turn * 3) % 3 == 0 && up == -6 && side > hull - 1.4 ? Mat.LAMP : Mat.DARK;
			return Mat.AIR;
		}
		if (side > HALF - 1 && side <= HALF) return up == 0 ? Mat.RIB : up <= 4 && rib ? up == 4 ? hash((int) Math.rint(turn), off > 0 ? 1 : 0, 5) < 0.45 ? Mat.LAMP : Mat.DARK : Mat.RIB : null;
		return house(x, y, z, r, angle, off, up);
	}

	/** Two places where the ring gave way, long ago. */
	private static boolean broken(double angle, int up, double off) {
		for (double gap : new double[]{-128, -32}) {
			double near = Math.abs(angle - gap) + 3.2 * (noise(off / 3.0 + 50, up / 3.0 + 50, 7) - 0.5);
			if (near < 6.5) return true;
		}
		return false;
	}

	/** Dwellings of the dwarves: heavy towers on the outer half of the deck, dark since they are gone. */
	private static Mat house(int x, int y, int z, double r, double angle, double off, int up) {
		int plot = (int) Math.rint(angle / 15);
		double along = (angle / 15 - plot) * 15 * Math.PI / 180 * r;
		if (Math.abs(angle - 90) < 14 || hash(plot, 0, 11) < 0.3) return null;
		boolean outer = hash(plot, 1, 11) < 0.7;
		double across = outer ? off - 7.5 : off + 7.5;
		int tall = 7 + (int) (16 * hash(plot, 2, 11));
		double w = 6.2 - up * 0.09, l = 5 - up * 0.06, a = Math.abs(along), b = Math.abs(across);
		if (up > tall || a > w || b > l) return null;
		if (up == tall) return a > w - 1.2 || b > l - 1.2 ? Mat.RIB : Mat.DARK;
		if (a < w - 1.2 && b < l - 1.2) return up % 6 == 5 ? Mat.GRATE : up % 6 == 4 && a < 0.7 && b < 0.7 ? Mat.LAMP : Mat.AIR;
		boolean door = up < 4 && a < 1.2 && (outer ? across < 0 : across > 0);
		if (door) return Mat.AIR;
		boolean corner = a > w - 1.2 && b > l - 1.2;
		if (corner || up % 6 == 5) return Mat.RIB;
		return up % 6 >= 2 && up % 6 <= 3 && (a > 1.8 && a < 3.4 || b < 0.8) ? Mat.GLASS : up == 0 ? Mat.DARK : Mat.BRICK;
	}

	/** A thin ring leaning over: {@code tilt} away from the horizontal, towards {@code heading}. */
	private static Mat slender(int x, int y, int z, double radius, double tilt, double heading, double thick) {
		double c = Math.cos(heading), s = Math.sin(heading);
		double u = x * c + z * s, v = -x * s + z * c, h = y - STAR_Y;
		double inPlane = u * Math.cos(tilt) + h * Math.sin(tilt), above = -u * Math.sin(tilt) + h * Math.cos(tilt);
		double off = Math.hypot(inPlane, v) - radius;
		double d = Math.max(Math.abs(off), Math.abs(above) * 1.4);
		if (d > thick) return null;
		double turn = Math.atan2(v, inPlane) * 18 / Math.PI;
		double near = Math.abs(turn - Math.rint(turn));
		return near < 0.1 ? d > thick - 1 ? Mat.LAMP : Mat.RIB : near < 0.2 ? Mat.RIB : Mat.STEEL;
	}

	/** The forge: a vault open towards the star, the iris in its frame, the crucible where the light falls. */
	private static Mat forge(int x, int y, int z) {
		int up = y - GROUND, side = Math.abs(x), dz = z - FORGE_Z;
		double eye = Math.hypot(x, y - STAR_Y);
		if (z >= IRIS_Z - 1 && z <= IRIS_Z + 1) {
			if (eye <= IRIS && z == IRIS_Z) return Mat.IRIS;
			if (eye <= IRIS) return Mat.AIR;
			if (eye <= IRIS + 3) return eye > IRIS + 2 ? Mat.RIB : ((int) Math.floor(Math.atan2(y - STAR_Y, x) * 6 / Math.PI + 24)) % 2 == 0 ? Mat.DARK : Mat.STEEL;
		}
		if (z < IRIS_Z + 2) return null;
		if (dz > HALF - 1) return null;
		int vault = 20 - (int) (side * side / 22.0);
		if (up < 0) {
			if (up < -2 || side > HALL) return null;
			if (up == -1) {
				boolean channel = side == 5 && dz > -9 && dz < 8;
				if (channel) return Mat.LAVA;
				if (side >= 4 && side <= 6 && dz >= -9 && dz <= 8) return Mat.RIB;
				return side == 0 && dz > -4 ? Mat.GRATE : (side + Math.abs(dz)) % 7 == 0 ? Mat.RIB : Mat.DARK;
			}
			return Mat.DARK;
		}
		if (up > vault + 1) return null;
		if (up > vault - 1) return Math.floorMod(dz, 7) == 0 ? Mat.RIB : Mat.STEEL;
		if (side >= HALL) {
			boolean arch = Math.floorMod(dz, 7) >= 2 && Math.floorMod(dz, 7) <= 5 && up < 7;
			return side > HALL ? null : arch ? Mat.AIR : up % 5 == 4 ? Mat.RIB : Mat.BRICK;
		}
		if (dz == HALF - 1) return side <= 2 && up < 6 ? Mat.AIR : up % 5 == 4 ? Mat.RIB : Mat.BRICK;
		// Two steps up to the crucible.
		int cz = z - CRUCIBLE_Z;
		if (side == 0 && cz == 0 && up == 1) return Mat.CRUCIBLE;
		if (up == 0 && side <= 1 && Math.abs(cz) <= 1) return Mat.RIB;
		if (up == 0 && side == HANDLE_X && z == HANDLE_Z) return Mat.HANDLE;
		// Chains, and the great moulds hanging from them.
		if (side == 9 && (dz == -5 || dz == 2)) return up > 9 ? Mat.CHAIN : up > 6 ? Mat.STEEL : Mat.AIR;
		if (side == 9 && up == 7 && (dz == 2 || dz == -5)) return Mat.EMBER;
		if (side >= 11 && side <= 12 && dz >= 5 && dz <= 7 && up < 3) return up == 0 && x < 0 && side == 11 ? Mat.FURNACE : Mat.BRICK;
		if (up == 0 && x == 8 && dz == 6) return Mat.ANVIL;
		if (up == 0 && x == CHEST_X && z == CHEST_Z) return Mat.CHEST;
		if (side == 12 && Math.floorMod(dz, 7) == 0 && up == 6) return Mat.LAMP;
		return Mat.AIR;
	}

	/** One of the frozen rocks drifting out there: its middle, and how far it may reach from there. */
	public record Boulder(double x, double y, double z, double radius) {
	}

	/** A square of that many blocks holds one at most. */
	public static final int BOULDER_CELL = CELL;

	/** The rock of that cell, or null. */
	public static Boulder boulder(int cx, int cz) {
		if (hash(cx, cz, 30) < 0.4) return null;
		double radius = 5 + 13 * Math.pow(hash(cx, cz, 31), 1.7), room = CELL / 2.0 - radius - 4;
		double mx = cx * CELL + CELL / 2.0 + (hash(cx, cz, 32) * 2 - 1) * room, mz = cz * CELL + CELL / 2.0 + (hash(cx, cz, 33) * 2 - 1) * room;
		return Math.hypot(mx, mz) < REACH + radius + 4 ? null : new Boulder(mx, 60 + 130 * hash(cx, cz, 34), mz, radius);
	}

	private static Mat rock(int x, int y, int z) {
		Boulder rock = boulder(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
		return rock == null ? Mat.AIR : within(rock, x, y, z);
	}

	/** Some have Uru in them. */
	public static Mat within(Boulder rock, int x, int y, int z) {
		double dx = x - rock.x, dy = (y - rock.y) * 1.3, dz = z - rock.z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (d > rock.radius) return Mat.AIR;
		double edge = rock.radius * (0.7 + 0.3 * noise(x / 4.0 + y / 5.0, z / 4.0 - y / 5.0, 35));
		if (d > edge) return Mat.AIR;
		if (y > rock.y && d > edge - 1.5) return Mat.ICE;
		return hash(Math.floorDiv(x, 2) * 131 + Math.floorDiv(y, 2), Math.floorDiv(z, 2), 38) < 0.006 ? Mat.URU : Mat.ROCK;
	}

	/** Nothing at all in that column: most of them. */
	public static boolean isVoid(int x, int z) {
		double r = Math.hypot(x, z);
		return r > RING + HALF + 5 && r <= REACH;
	}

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
