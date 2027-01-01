package com.mcumod.phases.symbiote;

/**
 * What a symbiote gives whoever it lives on, what it asks for, and what it cannot stand. It is over any hero, so what it gives is small.
 * No Minecraft types, unit-tested.
 */
public final class SymbioteRules {

	/** How full it may be, and how full it is when it jumps on somebody. */
	public static final float FULL = 100, AT_FIRST = 60;
	/** Below the first it asks, below the second it helps itself. */
	public static final float HUNGRY = 35, STARVING = 12;
	/** Lost in a second: at rest (a little over half an hour for all of it), and while it covers somebody. */
	static final float RESTING = 0.05f, COVERING = 0.25f;
	/** Ticks it stays out after the last blow, given or taken. */
	public static final int STAYS = 160;
	/** Ticks it cannot come out again after a sound that hurt it, and after fire. */
	public static final int STUNNED = 200, BURNT = 100;
	/** Seconds at least between two things it decides by itself. */
	public static final int DECIDES = 45;
	/** Meals in a row while it is already full before it has a child: Carnage. */
	public static final int GREEDY = 8;
	/** Seconds after which a meal too many is forgotten. */
	public static final int DIGESTS = 600;
	/** Tolls of a bell, close together, that tear it off; and the ticks they have to be in. */
	public static final int TOLLS = 3, TOLLING = 200;

	private SymbioteRules() {
	}

	public static float hunger(float food, boolean covers) {
		return Math.max(0, food - (covers ? COVERING : RESTING));
	}

	public static float eat(float food, float meal) {
		return Math.min(FULL, food + meal);
	}

	/** What a creature it kills is worth: a big one more than a small one, none enough for all of it. */
	public static float prey(float mostHealth) {
		return Math.clamp(mostHealth * 0.6f, 4, 40);
	}

	/** Whether that meal was one too many. */
	public static boolean isTooMuch(float food, float meal) {
		return food >= FULL - 1 && meal > 0;
	}

	/** More on each bare blow; less when it is hungry, nothing when it starves. */
	public static float claws(float food) {
		return food < STARVING ? 0 : food < HUNGRY ? 2 : 4;
	}

	/** What is left of a blow on whoever it covers. */
	public static float left(boolean covers, float food) {
		return !covers || food < STARVING ? 1 : 0.8f;
	}

	/** What fire and great noises do to whoever it lives on. */
	public static float weakness(boolean fire, boolean sound) {
		return sound ? 1.75f : fire ? 1.5f : 1;
	}

	/** Whether it comes out: somebody fights, and nothing has just hurt it. */
	public static boolean covers(long now, long lastBlow, long stunnedUntil) {
		return now >= stunnedUntil && lastBlow > 0 && now - lastBlow < STAYS;
	}

	/** Whether it does something by itself: only when it starves, and not too often. */
	public static boolean decides(float food, int secondsSince) {
		return food < STARVING && secondsSince >= DECIDES;
	}
}
