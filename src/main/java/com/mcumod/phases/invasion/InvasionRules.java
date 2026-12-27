package com.mcumod.phases.invasion;

/** The figures of an invasion, and nothing of the game: how long, how many, and when it moves on. */
public final class InvasionRules {

	public enum Stage {
		/** Announced: the machine wakes up. */
		NOTICE,
		RISING, OPENING,
		/** One wave after the other. */
		WAVES,
		/** The last one is through: a few more now and then, until somebody shuts the hole. */
		HOLD,
		CLOSING;

		/** Ticks before the next, 0 when something else than time decides. */
		public int lasts() {
			return switch (this) {
				case NOTICE -> SkyHole.CHARGES;
				case RISING -> SkyHole.RISES;
				case OPENING -> SkyHole.OPENS;
				case CLOSING -> SkyHole.CLOSES;
				default -> 0;
			};
		}
	}

	/** Who comes. */
	public record Wave(int soldiers, int lancers, int chariots, int leviathans) {
		public static final Wave NONE = new Wave(0, 0, 0, 0);

		public int size() {
			return soldiers + lancers + chariots + leviathans;
		}

		Wave plus(int soldiers, int lancers, int chariots, int leviathans) {
			return new Wave(this.soldiers + soldiers, this.lancers + lancers, this.chariots + chariots, this.leviathans + leviathans);
		}
	}

	private static final Wave[] WAVES = {new Wave(4, 2, 0, 0), new Wave(3, 3, 2, 0), new Wave(4, 4, 3, 0), new Wave(3, 3, 2, 1)};
	public static final int LAST = WAVES.length;
	/** Of quiet between two waves, and the longest one may last: nobody has to hunt for the very last of them. */
	public static final int BREATH = 100, LONGEST = 1800;
	/** Ticks between two who come out. */
	public static final int PACE = 14;
	public static final int REINFORCE = 440, BATCHES = 10, BATCH = 3;
	/** With nobody near for that long, it is over. Counted while the world runs only, so that one may leave the game in the middle. */
	public static final int DESERTED = 2400;
	/** One that nobody asked for shuts by itself, a while after its last soldier. */
	public static final int WITHERS = 1200;
	/** How near counts as taking part, seeing the bar, and having shut it. */
	public static final double THERE = 160, SEES = 144, CLOSED_WITH = 96;
	/** Invasions nobody asked for: this far from every player and from where the world begins, and at most one every three days. */
	public static final double APART = 100, SPAWN = 200;
	public static final long REST = 72000;
	/** Asked once a minute for each player who may meet one: about once in five hours. */
	public static final int RARE = 300;
	private static final int FEW = 14, MORE = 6, MOST = 32;

	private InvasionRules() {
	}

	/** @param number from 1 */
	public static Wave wave(int number, int players) {
		Wave one = WAVES[Math.clamp(number, 1, LAST) - 1];
		double more = 1 + 0.5 * (Math.max(1, players) - 1);
		return new Wave((int) Math.round(one.soldiers * more), (int) Math.round(one.lancers * more), (int) Math.round(one.chariots * more), one.leviathans);
	}

	/**
	 * How many may be there at once.
	 *
	 * @param tick what a tick of the server takes, in ms: one that already works hard gets fewer of them
	 */
	public static int cap(int players, double tick) {
		int most = Math.min(MOST, FEW + MORE * (Math.max(1, players) - 1));
		return tick > 40 ? most / 2 : tick > 28 ? most * 3 / 4 : most;
	}

	/** Whether the wave is over: few enough are left, or it lasted long enough. The Leviathan has to fall, or time to pass. */
	public static boolean over(int left, boolean leviathan, int clock) {
		return clock >= LONGEST || left <= 2 && !leviathan;
	}

	/** The beam holds until the last of them are through; from then on the scepter cuts it. */
	public static boolean canClose(Stage stage, int wave, int toCome) {
		return stage == Stage.HOLD || stage == Stage.WAVES && wave >= LAST && toCome == 0;
	}

	public static boolean reinforces(int batches, int alive, int cap) {
		return batches < BATCHES && alive <= Math.max(3, cap / 3);
	}

	/** Part of the bar that is full. */
	public static float bar(int left, int size) {
		return size <= 0 ? 0f : Math.clamp(left / (float) size, 0f, 1f);
	}
}
