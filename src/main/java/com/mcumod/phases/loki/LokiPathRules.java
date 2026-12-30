package com.mcumod.phases.loki;

/** The numbers of the hero path of Loki, and what decides without looking at the world. No game class in here. */
public final class LokiPathRules {

	/** How far his bolts reach, and what they do before anything that was learnt. */
	public static final double BOLT_RANGE = 24;
	public static final float BOLT = 5.5f, BLADE = 5f;
	/** What a player takes, of what anybody else would. */
	public static final float PLAYERS = 0.5f;
	/** More for whoever has eyes for a double; from the back with his daggers; and for the conqueror's bolts. */
	public static final float FOOLED = 1.25f, BACK = 1.5f, CONQUEROR = 1.25f;
	/** Less from a trickster. */
	public static final double TRICKSTER = 0.85;

	/** Ticks a double lasts, and those it takes to come or to go. */
	public static final int DOUBLE_LASTS = 200, RIPPLE = 9;
	/** How far it walks, how far it draws whoever hunts, and how long somebody just struck by its owner is not fooled. */
	public static final double WALKS = 16, LURES = 20;
	public static final int KNOWS_BETTER = 40;

	public static final int VANISHED = 60, BORROWED = 900;
	/** The others make him out from that close. */
	public static final double SHIMMER = 5;

	public static final double EXCHANGE_RANGE = 32;
	/** Of the light in a double. */
	public static final double BURST = 3.5;
	public static final int BLIND = 50, SLOW = 80;

	/** Ticks between the sign on the ground and the first blade, then between two falls of them. */
	public static final int SIGN = 20, FALL = 6, FALLS = 4;
	/** They are seen coming down that long before they land. */
	public static final int COMING = 5;
	public static final double RAIN_RANGE = 14, RAIN = 3.5;

	/** Struck that many times before the first of them is forgotten, one fights for him that long. */
	public static final int BLOWS = 3, REMEMBERED = 160, BENT = 120;

	private LokiPathRules() {
	}

	/** Ticks of an illusion for somebody with that rank in making them last. */
	public static int lasts(int base, int rank, boolean conqueror) {
		int ticks = Math.round(base * (1 + 0.2f * rank));
		return conqueror ? ticks / 2 : ticks;
	}

	/** How many doubles somebody may have about. */
	public static int doubles(boolean second) {
		return second ? 2 : 1;
	}

	/** @param base what the bolt does once everything learnt is counted */
	public static float bolt(float base, boolean fooled, boolean conqueror, boolean player) {
		return base * (fooled ? FOOLED : 1) * (conqueror ? CONQUEROR : 1) * (player ? PLAYERS : 1);
	}

	public static float blade(float base, boolean player) {
		return base * (player ? PLAYERS : 1);
	}

	/** What the daggers do from behind: only half of what is more, on a player. */
	public static float back(float damage, boolean player) {
		return damage * (1 + (BACK - 1) * (player ? PLAYERS : 1));
	}

	/** @param facing the way they look and the way to the other, both flat and of length one, multiplied */
	public static boolean isBehind(double facing) {
		return facing < -0.35;
	}

	/** Whether something is what they look at, within some twenty-five degrees. */
	public static boolean looksAt(double facing) {
		return facing > 0.9;
	}

	/**
	 * Whether a double draws somebody.
	 *
	 * @param hunts   its owner is whom they are after
	 * @param idle    a monster after nobody
	 * @param since   ticks since its owner struck them: they know which one is real for a moment
	 */
	public static boolean isDrawn(boolean hunts, boolean idle, double distance, long since) {
		return (hunts || idle) && distance <= LURES && since >= KNOWS_BETTER;
	}

	public static double burst(int rank) {
		return BURST + 0.75 * rank;
	}

	public static int blinds(int rank, boolean player) {
		int ticks = BLIND + 15 * rank;
		return player ? ticks / 2 : ticks;
	}

	/** Blades that fall at each time, all over the circle. Only what is seen: the blow is the same everywhere in it. */
	public static int blades(int rank) {
		return 9 + 3 * rank;
	}

	/** What better forged blades add. */
	public static float forged(float base, int rank) {
		return base * (1 + 0.12f * rank);
	}

	/** Blows by one's magic, counted for one creature. */
	public record Blows(int count, long last) {

		public static final Blows NONE = new Blows(0, Long.MIN_VALUE / 2);

		public Blows more(long now) {
			return new Blows(now - last > REMEMBERED ? 1 : count + 1, now);
		}

		public boolean isEnough() {
			return count >= BLOWS;
		}
	}

	/** Of the places of one's doubles, the one looked at most; those behind count too. @param facing one number each, see {@link #looksAt}; -1 to 1 */
	public static int closest(double[] facing) {
		int best = -1;
		for (int i = 0; i < facing.length; i++) if (!Double.isNaN(facing[i]) && (best < 0 || facing[i] > facing[best])) best = i;
		return best;
	}

	/**
	 * How wide and how tall a double looks while it comes or goes, 1 for whole: it wavers like water, and is never simply there.
	 *
	 * @param progress 0 for nothing of it, 1 for all of it
	 */
	public static float[] ripple(float progress) {
		float p = Math.clamp(progress, 0f, 1f);
		float wave = (float) Math.sin(p * Math.PI * 4) * 0.22f * (1 - p);
		return new float[]{Math.max(0f, (float) Math.sqrt(p) + wave), Math.max(0f, 1 + (1 - p) * 0.18f - wave * 0.5f)};
	}
}
