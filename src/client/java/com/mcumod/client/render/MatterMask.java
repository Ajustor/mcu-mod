package com.mcumod.client.render;

/**
 * Two masks for what covers a body only in part. The game dissolves a texture by comparing one opacity with one mask: whatever is more
 * opaque there than the colour is left out. The mask of the holes says how much of its part has to be covered for each pixel to be: one
 * still picture gives them all, always at the same places, and they close the way they came. Three depths are cut out of it: what covers,
 * what is under it, and the body in the heart of the bigger holes. The mask of the wave says when each pixel is reached as it spreads;
 * for that time only, both have to be put together, one picture for each level. Numbers only, unit-tested.
 */
public final class MatterMask {

	/** How many steps there are between nothing and everything, for as long as it spreads. */
	public static final int LEVELS = 16;
	/** Opacity of what is never covered, and that of a wave that has gone everywhere. */
	static final int NEVER = 255;
	private static final int EVERYWHERE = 254;
	/** The mask of the holes goes from the first pixel covered to the last one. */
	static final int FIRST = 2, LAST = 250;
	/** No body is seen down to that much cover; a third of the holes is body at that much. A straight line goes through both. */
	private static final float ALL_UNDER = 0.6f, SOME_BODY = 0.28f, BODY = 1f / 3;
	/** Of a part, at the most: how wide the edge that crawls is, and how much it comes and goes. */
	private static final float EDGE = 0.07f, BREATH = 0.03f;

	private MatterMask() {
	}

	/** How much of a part is covered by either of the first two depths, for that much of the first one: the body has the rest. */
	public static float under(float cover) {
		float slope = (1f - SOME_BODY) * BODY / (ALL_UNDER - SOME_BODY);
		return 1f - Math.max(0f, slope * (ALL_UNDER - Math.max(0f, cover)));
	}

	/** Whether that pixel is covered. @param rank opacity of the mask of the holes */
	static boolean covers(int rank, float cover) {
		return rank <= opacity(cover);
	}

	private static int opacity(float cover) {
		return cover >= 1f ? LAST : FIRST - 1 + Math.round(Math.max(0f, cover) * (LAST - FIRST));
	}

	/** Colour that draws that much of a part, whatever it is made of. */
	static int share(float cover, int rgb) {
		return opacity(cover) << 24 | rgb;
	}

	/** Up to where the edge that crawls goes: a little ahead of what has settled, it comes and goes, and never fills more than half of the holes. */
	static float crawling(float cover, float stirs, float ticks, float speed) {
		return cover + stirs * Math.min((1f - cover) / 2, EDGE + BREATH * (float) Math.sin(ticks * speed));
	}

	/** While it spreads. */
	static int level(float cover) {
		return Math.clamp(Math.round(cover * LEVELS), 0, LEVELS);
	}

	/** Opacity of both masks together. */
	static int both(int wave, int rank, float cover) {
		return covers(rank, cover) ? Math.min(EVERYWHERE, wave) : NEVER;
	}

	/** Colour that draws whatever a wave has reached so far, 0 to 1. */
	static int reach(float wave) {
		return Math.min(EVERYWHERE, Math.round(255 * Math.clamp(wave, 0f, 1f))) << 24 | 0xFFFFFF;
	}
}
