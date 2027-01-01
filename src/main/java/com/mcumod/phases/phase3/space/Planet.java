package com.mcumod.phases.phase3.space;

/**
 * What one finds in space and where, in blocks: plain numbers, no game class. All are as big as the Earth, so that landing
 * is the same everywhere ({@link Orbit}). The first four stand at the corners of a square, a minute of flight away at most; the next one
 * is on the other side of the Earth.
 */
public enum Planet {

	EARTH("minecraft:overworld", 0, Orbit.MIDDLE_Y, 0, 0, 0),
	/** Down at the foot of the mountain, facing the eclipse. */
	VORMIR("mcu:vormir", -300, Orbit.MIDDLE_Y, -2700, -5, 133),
	/** South of the sundial. */
	TITAN("mcu:titan", -2700, Orbit.MIDDLE_Y, 300, 0, 64),
	/** On the island in front of the temple, never under water. */
	MORAG("mcu:morag", 2300, Orbit.MIDDLE_Y, 700, 0, 96),
	/** No planet: a star within its rings. Its blocks are where the picture shows them, {@link #OPEN_DOWN} lower. */
	NIDAVELLIR("mcu:nidavellir", -2900, 40, -2500, 0, 0),
	/** No planet either: a head, whose eyes look south. Open like Nidavellir, and as high. */
	KNOWHERE("mcu:knowhere", 2300, 40, -2000, 0, 0);

	/** What is in the middle of the worlds without air is this much higher in its own world than in space. */
	public static final int OPEN_DOWN = 88;
	/** Those worlds end there; one leaves it a little further than one enters. */
	public static final double ENTERED = 300, LEFT = 316;

	/** Id of the world. */
	public final String world;
	/** Its middle, in space. */
	public final int x, y, z;
	/** Where the ship comes down. */
	public final int landX, landZ;

	Planet(String world, int x, double y, int z, int landX, int landZ) {
		this.world = world;
		this.x = x;
		this.y = (int) y;
		this.z = z;
		this.landX = landX;
		this.landZ = landZ;
	}

	/** Air to come down through. */
	public boolean hasAir() {
		return this != NIDAVELLIR && this != KNOWHERE;
	}

	public Orbit.Point from(double px, double py, double pz) {
		return new Orbit.Point(px - x, py - y, pz - z);
	}

	/** Whichever is nearest to that place of space. */
	public static Planet nearest(double x, double y, double z) {
		Planet best = EARTH;
		for (Planet one : values()) if (one.from(x, y, z).length() < best.from(x, y, z).length()) best = one;
		return best;
	}

	/** The world with that id, or null. */
	public static Planet of(String world) {
		for (Planet one : values()) if (world.equals(one.world)) return one;
		return null;
	}
}
