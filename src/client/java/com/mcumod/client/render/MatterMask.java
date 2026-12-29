package com.mcumod.client.render;

/**
 * Two masks in one, for what covers a body only in part. The game dissolves a texture by comparing one opacity with one mask: whatever
 * is more opaque there than the colour is left out. The first mask says when a wave reaches each pixel, and the second how much of its
 * part has to be covered for that pixel to be; the pixels the second one leaves out are made too opaque for any wave. Numbers only,
 * unit-tested.
 */
public final class MatterMask {

	/** How many steps there are between nothing and everything. */
	public static final int LEVELS = 32;
	/** Opacity of what no wave reaches, and that of a wave that has gone everywhere. */
	static final int NEVER = 255;
	private static final int EVERYWHERE = 254;
	/** The second mask goes from the first pixel covered to the last one. */
	static final int FIRST = 2, LAST = 250;

	private MatterMask() {
	}

	/** The last one is for all of it, and nothing less. */
	public static int level(float cover) {
		return cover >= 1f ? LEVELS : Math.clamp(Math.round(cover * LEVELS), 0, LEVELS - 1);
	}

	/** @param rank opacity of the second mask */
	static boolean isBare(int rank, int level) {
		return level < LEVELS && (rank - FIRST) * LEVELS >= level * (LAST - FIRST);
	}

	/** Opacity of both together. */
	static int both(int wave, int rank, int level) {
		return isBare(rank, level) ? NEVER : Math.min(EVERYWHERE, wave);
	}

	/** Colour that draws whatever a wave has reached so far, 0 to 1. */
	static int reach(float wave) {
		return Math.min(EVERYWHERE, Math.round(255 * Math.clamp(wave, 0f, 1f))) << 24 | 0xFFFFFF;
	}

	/** Level of what crawls: a little ahead of what has settled, it comes and goes, and never fills more than half of the holes. */
	static int crawling(int level, float ticks, float speed) {
		return level + Math.min((LEVELS - level) / 2, 2 + Math.round((float) Math.sin(ticks * speed)));
	}
}
