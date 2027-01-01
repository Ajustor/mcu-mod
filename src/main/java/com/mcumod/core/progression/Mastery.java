package com.mcumod.core.progression;

import java.util.Set;

/**
 * What long practice brings from level 10 on: shorter cooldowns, and less time to prepare what needs some. Only for what one has
 * learnt or carries in one's blood: a machine, a stone or a disc is no faster in expert hands.
 */
public final class Mastery {

	private static final Set<String> PATHS = Set.of("mystic", "soldier", "thor", "hulk", "spider", "panther", "agent", "loki", "chaos", "cosmic");
	/** The levels it grows between. It was once the last level: those above change nothing to it. */
	private static final int FROM = 10, FULL = 20;
	private static final float COOLDOWN = 0.4f, CHARGE = 0.5f;
	/** Never more than this, whatever adds up. */
	private static final float MOST = 0.85f;

	private Mastery() {
	}

	public static boolean covers(String path) {
		return path != null && PATHS.contains(path);
	}

	private static float share(String path, int level) {
		return covers(path) ? Math.clamp((level - FROM) / (float) (FULL - FROM), 0f, 1f) : 0f;
	}

	/** Share of the cooldown practice takes off, 0 to 0.4. */
	public static float cooldown(String path, int level) {
		return COOLDOWN * share(path, level);
	}

	/** Share of the preparation practice takes off, 0 to 0.5. */
	public static float charge(String path, int level) {
		return CHARGE * share(path, level);
	}

	/** Both together: what was bought in the skill tree, then practice on what is left. */
	public static float haste(float bought, String path, int level) {
		return Math.min(MOST, 1f - (1f - bought) * (1f - cooldown(path, level)));
	}
}
