package com.mcumod.phases.ultron;

/** The figures of the uprising of Sokovia, and nothing of the game: how long, how many, and when it moves on. */
public final class UprisingRules {

	/** Saved by name. */
	public enum Stage {
		/** Announced: the core lights up, time to get ready. */
		NOTICE,
		/** The ground shakes, and the town seems to leave it. */
		QUAKE,
		/** One wave after the other, towards the core. */
		WAVES,
		/** The town held: the one who sent them comes himself. */
		MASTER,
		/** Won, lost or left: everything comes back down. */
		SETTLING;

		/** Ticks before the next, 0 when something else than time decides. */
		public int lasts() {
			return switch (this) {
				case NOTICE -> 180;
				case QUAKE -> 120;
				case SETTLING -> 110;
				default -> 0;
			};
		}

		public static Stage of(String name) {
			for (Stage one : values()) if (one.name().equalsIgnoreCase(name)) return one;
			return SETTLING; // from a version that knows better: nothing of it stays
		}
	}

	/** Who comes. */
	public record Wave(int sentinels, int strikers, int carriers) {
		public static final Wave NONE = new Wave(0, 0, 0);

		public int size() {
			return sentinels + strikers + carriers;
		}

		public Wave plus(int sentinels, int strikers, int carriers) {
			return new Wave(this.sentinels + sentinels, this.strikers + strikers, this.carriers + carriers);
		}
	}

	private static final Wave[] WAVES = {new Wave(3, 3, 0), new Wave(3, 4, 1), new Wave(4, 4, 2)};
	public static final int LAST = WAVES.length;
	/** Of quiet between two waves, and the longest one may last. */
	public static final int BREATH = 110, LONGEST = 1800;
	/** Ticks between two who arrive. */
	public static final int PACE = 16;
	/** With nobody near for that long, it is over. */
	public static final int DESERTED = 2400;
	public static final double THERE = 160, SEES = 144, SHARED = 96;
	/** Those nobody called: this far from every player and from where the world begins. */
	public static final double APART = 100, SPAWN = 200;
	public static final long REST = 96000;
	/** Asked once a minute for each player who may meet one. */
	public static final int RARE = 400;
	/** What the core can take, what one blow takes from it, what comes back between two waves. */
	public static final int CORE = 100, BLOW = 1, MENDS = 30;
	private static final int FEW = 10, MORE = 5, MOST = 28;

	private UprisingRules() {
	}

	/** @param number from 1 */
	public static Wave wave(int number, int players) {
		Wave one = WAVES[Math.clamp(number, 1, LAST) - 1];
		double more = 1 + 0.5 * (Math.max(1, players) - 1);
		return new Wave((int) Math.round(one.sentinels * more), (int) Math.round(one.strikers * more), (int) Math.round(one.carriers * more));
	}

	/** Whoever held the town once starts at the last wave: a boss that is lost does not cost all of it again. */
	public static int first(boolean held) {
		return held ? LAST : 1;
	}

	/** How many may be there at once; fewer when the server already works hard. */
	public static int cap(int players, double tick) {
		int most = Math.min(MOST, FEW + MORE * (Math.max(1, players) - 1));
		return tick > 40 ? most / 2 : tick > 28 ? most * 3 / 4 : most;
	}

	public static boolean over(int left, int clock) {
		return clock >= LONGEST || left <= 1;
	}

	public static int strike(int core, int blow) {
		return Math.max(0, core - blow);
	}

	public static int mend(int core) {
		return Math.min(CORE, core + MENDS);
	}

	/** Part of the bar that is full. */
	public static float bar(int left, int size) {
		return size <= 0 ? 0f : Math.clamp(left / (float) size, 0f, 1f);
	}

	/** Whether that one goes for the core: every other one, never more than half of them. */
	public static boolean seeks(int number) {
		return number % 2 == 0;
	}
}
