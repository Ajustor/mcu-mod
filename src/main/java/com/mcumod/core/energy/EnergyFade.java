package com.mcumod.core.energy;

/**
 * How a dome goes and comes back, from the time alone. Going, it flares, then melts from the top down; coming, it climbs back from the
 * ground and closes at the top. What it hides is unveiled at the height of the flare, so that nobody sees it jump into place.
 */
public final class EnergyFade {

	/** Ticks until the flare is at its height; until everything is melted, or closed again. */
	public static final int FLARE = 16, MELTS = 90;

	private EnergyFade() {
	}

	/** Lowest height of what is already gone: 1 when whole, 0 when nothing is left. In parts of the height of the dome. */
	public static float edge(boolean up, double since) {
		float t = (float) Math.clamp(up ? since / MELTS : (since - FLARE) / (MELTS - FLARE), 0, 1);
		return up ? smooth(t) : 1 - smooth(t);
	}

	/** How opaque the surface is beyond its usual self, 0 to 1. */
	public static float flare(boolean up, double since) {
		if (up) return since < MELTS ? 1 : (float) Math.clamp(1 - (since - MELTS) / FLARE, 0, 1);
		return since >= MELTS ? 0 : smooth((float) Math.clamp(since / FLARE, 0, 1));
	}

	/** Whether what is under it is out of sight from outside. */
	public static boolean veils(boolean up, double since) {
		return up ? since >= MELTS : since < FLARE;
	}

	private static float smooth(float t) {
		return t * t * (3 - 2 * t);
	}
}
