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
	/** Ticks it is seen when it comes over somebody by itself. */
	public static final int SHOWS = 60;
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

	/** Two blows of its claws, then its blade, as long as each comes soon after the one before. */
	public static final float CLAW = 6, BLADE = 10;
	public static final int CHAIN = 20, CLAWS_REST = 8;
	static final double CLAW_REACH = 3.5, CLAW_WIDE = 50, BLADE_REACH = 5, BLADE_WIDE = 70;

	/** An arm that grows out to somebody, or to something one can be pulled to. Ticks it may pull. */
	public static final float LASH_DAMAGE = 4, LASH_COST = 3;
	public static final int LASH_REST = 30, LASH_LASTS = 30;
	public static final double LASH_REACH = 16;
	static final double LASH_SPEED = 1.1, LASH_BREAKS = 24, LASH_NEAR = 2;
	/** Ticks after it during which its host does not fall hard. */
	static final int LASH_SOFT = 40;

	/** Held in front: what goes through it, and what it costs in a second. */
	public static final float SHIELD_LEFT = 0.3f, SHIELD_COST = 1.5f;
	public static final int SHIELD_REST = 20;
	static final double SHIELD_SLOW = -0.4;

	/** Out of the whole body. */
	public static final float SPIKE = 10, SPIKES_COST = 15;
	public static final int SPIKES_REST = 200;
	public static final double SPIKES_REACH = 5;

	/** Somebody who has less than that share of their health is eaten whole. */
	static final float DEVOUR_UNDER = 0.3f;
	public static final float DEVOUR_HEALS = 6, DEVOUR_HURTS = 6;
	public static final int DEVOUR_REST = 100;
	static final double DEVOUR_REACH = 3;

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

	/** Whether it can come out, or stay out: there is strength left in it, and nothing has just hurt it. */
	public static boolean mayComeOut(float food, long now, long stunnedUntil) {
		return food > 0 && now >= stunnedUntil;
	}

	/** Whether it has the strength for that. Starving, it only does what costs nothing: enough to feed. */
	public static boolean mayUse(float food, float cost) {
		return cost <= 0 || food >= STARVING && food >= cost;
	}

	/** Which blow comes next, 0 and 1 the claws, 2 the blade. Starving it has none. */
	public static int strike(int before, long ticksSince, boolean starving) {
		int next = ticksSince > CHAIN ? 0 : (before + 1) % 3;
		return next == 2 && starving ? 0 : next;
	}

	/** Less than 80 degrees to either side of where they look. */
	public static boolean isInFront(double lookX, double lookZ, double toX, double toZ) {
		double both = Math.hypot(lookX, lookZ) * Math.hypot(toX, toZ);
		return both < 1e-6 || (lookX * toX + lookZ * toZ) / both > 0.1737;
	}

	/** Whether it eats them whole. @param spared one of the great, or a player */
	public static boolean devours(float health, float most, boolean spared) {
		return !spared && health < most * DEVOUR_UNDER;
	}

	/** What a blow does to them: half to a player. */
	static float against(float damage, boolean player) {
		return player ? damage / 2 : damage;
	}

	/** Whether it does something by itself: only when it starves, and not too often. */
	public static boolean decides(float food, int secondsSince) {
		return food < STARVING && secondsSince >= DECIDES;
	}
}
