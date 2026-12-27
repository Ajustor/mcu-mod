package com.mcumod.phases.hela;

/** The figures of Ragnarok, and nothing of the game: how long, how many, and when it moves on. */
public final class RagnarokRules {

	/** Saved by name. */
	public enum Stage {
		/** Heimdall sounds the horn: green embers, time to get ready. */
		NOTICE,
		/** The dead march over the bridge, one wave after the other. */
		WAVES,
		/** The bridge held: the one who raised them waits in the throne room. */
		THRONE,
		/** Won, lost or left: the sky clears. */
		SETTLING;

		/** Ticks before the next, 0 when something else than time decides. */
		public int lasts() {
			return switch (this) {
				case NOTICE -> 200;
				case SETTLING -> 120;
				default -> 0;
			};
		}

		public static Stage of(String name) {
			for (Stage one : values()) if (one.name().equalsIgnoreCase(name)) return one;
			return SETTLING; // from a version that knows better: nothing of it stays
		}
	}

	/** Who comes. */
	public record Wave(int warriors, int archers) {
		public static final Wave NONE = new Wave(0, 0);

		public int size() {
			return warriors + archers;
		}

		public Wave plus(int warriors, int archers) {
			return new Wave(this.warriors + warriors, this.archers + archers);
		}
	}

	private static final Wave[] WAVES = {new Wave(6, 1), new Wave(6, 3), new Wave(5, 3)};
	/** The last one follows Fenris. */
	public static final int LAST = WAVES.length;
	/** Of quiet between two waves, and the longest one may last. */
	public static final int BREATH = 110, LONGEST = 2000;
	/** Ticks between two who rise. */
	public static final int PACE = 14;
	/** With nobody in Asgard for that long, it is over. */
	public static final int DESERTED = 2400;
	/** Those who see the bars, and those for whom a bridge that holds counts: all of the bridge, the avenue, the palace. */
	public static final double SEES = 340, SHARED = 200;
	/** What the observatory can take, what one blow takes from it, what comes back between two waves. */
	public static final int GATE = 100, BLOW = 1, MENDS = 30;
	private static final int FEW = 10, MORE = 5, MOST = 26;

	/** Where Fenris is met, where the dead rise, counted along the bridge towards the observatory. */
	public static final int FENRIS_Z = 150, RISE_Z = 146, RISE_LONG = 22;
	/** Ticks from the bridge that holds to Hela in the palace, and before she comes back when she lost sight of everybody. */
	public static final int COMES = 40, BACK = 100;

	private RagnarokRules() {
	}

	/** @param number from 1 */
	public static Wave wave(int number, int players) {
		Wave one = WAVES[Math.clamp(number, 1, LAST) - 1];
		double more = 1 + 0.5 * (Math.max(1, players) - 1);
		return new Wave((int) Math.round(one.warriors * more), (int) Math.round(one.archers * more));
	}

	/** How many may be there at once; fewer when the server already works hard. */
	public static int cap(int players, double tick) {
		int most = Math.min(MOST, FEW + MORE * (Math.max(1, players) - 1));
		return tick > 40 ? most / 2 : tick > 28 ? most * 3 / 4 : most;
	}

	/** Whether the next wave comes: this one is down to its last, or drags on. Never while Fenris stands. */
	public static boolean over(int left, int clock, boolean fenris) {
		return !fenris && (clock >= LONGEST || left <= 1);
	}

	public static int strike(int gate, int blow) {
		return Math.max(0, gate - blow);
	}

	public static int mend(int gate) {
		return Math.min(GATE, gate + MENDS);
	}

	/** Part of the bar that is full. */
	public static float bar(int left, int size) {
		return size <= 0 ? 0f : Math.clamp(left / (float) size, 0f, 1f);
	}

	/** Whether that one goes for the observatory, whoever is in the way: two out of three warriors. */
	public static boolean marches(int number) {
		return number % 3 != 2;
	}

	/** Where someone who held the bridge before begins: before Hela, unless their story still waits for Fenris. */
	public static Stage first(boolean held, boolean wantsFenris) {
		return held && !wantsFenris ? Stage.THRONE : Stage.NOTICE;
	}
}
