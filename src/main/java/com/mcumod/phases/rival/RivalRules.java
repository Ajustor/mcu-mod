package com.mcumod.phases.rival;

import java.util.HashMap;
import java.util.Map;

/** Numbers and rules of all rivals, without anything of the game. */
public final class RivalRules {

	/** Meetings: the first two he leaves, the third is the duel; whatever comes after is a revenge. */
	public static final int FIRST = 0, SECOND = 1, DUEL = 2, REVENGE = 3;
	/** What he gets used to at each meeting, and at most. */
	public static final float LEARNS = 0.125f, MOST = 0.25f;
	/** Ticks between two revenges, ten days of the game, and how many there are. */
	public static final long PEACE = 240_000;
	public static final int REVENGES = 5;
	/** Ticks between his announcement and himself; before he tries again, having found no place or no victory; and on his knees. */
	public static final int WARNS = 100, NO_ROOM = 400, AGAIN = 3600, KNEELS = 70, LEAVES = 14;
	/** How near to his lair the duel takes place. */
	public static final double LAIR = 60;
	/** Ticks at most between two of the kills of a super-soldier; and without a scratch, for the mystic arts. */
	public static final int STREAK = 200, UNHURT = 400;

	private RivalRules() {
	}

	/** The part of his life he runs away at. Nothing for a duel. */
	public static float flees(int meeting) {
		return meeting == FIRST ? 0.5f : meeting == SECOND ? 0.25f : 0;
	}

	/** @param level of the hero, on the path he is the rival of @param revenges he has already had */
	public static double health(double base, int level, int revenges, int players) {
		return base * (0.7 + 0.02 * Math.clamp(level, 1, 35)) * (1 + 0.1 * revenges) * (1 + 0.6 * Math.max(0, players - 1));
	}

	/** Whether he has only the one he came for in mind: fifteen seconds of every twenty. */
	public static boolean minds(int ticks) {
		return ticks % 400 < 300;
	}

	/** What his blows are worth, of what is written. */
	public static float strength(int level, int revenges) {
		return 0.8f + 0.012f * Math.clamp(level, 1, 35) + 0.06f * revenges;
	}

	/** What he remembers after a meeting: a little more against what hurt him most in it. @param taken by what it came from */
	public static Map<String, Float> learn(Map<String, Float> marks, Map<String, Float> taken) {
		String worst = taken.entrySet().stream().filter(one -> one.getValue() > 0).max(Map.Entry.<String, Float>comparingByValue().thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey).orElse(null);
		if (worst == null) return marks;
		Map<String, Float> after = new HashMap<>(marks);
		after.merge(worst, LEARNS, (a, b) -> Math.min(MOST, a + b));
		return Map.copyOf(after);
	}

	/** What is left of a blow of that sort. */
	public static float left(Map<String, Float> marks, String family) {
		return 1 - Math.min(MOST, marks.getOrDefault(family, 0f));
	}

	public static boolean isDueForRevenge(int revenges, long next, long now) {
		return revenges < REVENGES && now >= next;
	}
}
