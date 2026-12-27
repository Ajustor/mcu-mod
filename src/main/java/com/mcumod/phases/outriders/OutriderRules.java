package com.mcumod.phases.outriders;

/** The figures of the assault on the hidden city, and nothing of the game: how long, how many, what gives way, and when it moves on. */
public final class OutriderRules {

	/** Saved by name. */
	public enum Stage {
		/** The alarm: the sky darkens, the ships fall. */
		NOTICE,
		/** They throw themselves at the dome, one wave after the other. */
		WAVES,
		/** A section of it is open: the last of them go in, behind their two lieutenants. */
		LAST,
		/** Won, lost or left: the ships go, the sky clears, the city is put back. */
		SETTLING;

		/** Ticks before the next, 0 when something else than time decides. */
		public int lasts() {
			return switch (this) {
				case NOTICE -> 300;
				case SETTLING -> 160;
				default -> 0;
			};
		}

		public static Stage of(String name) {
			for (Stage one : values()) if (one.name().equalsIgnoreCase(name)) return one;
			return SETTLING; // from a version that knows better: nothing of it stays
		}
	}

	private static final int[] WAVES = {8, 11, 14};
	private static final int LAST_ONES = 10;
	/** Waves against the dome, before the last one goes through it. */
	public static final int LAST = WAVES.length;
	/** Of quiet between two waves, and the longest one may last: nobody has to hunt for the very last of them. */
	public static final int BREATH = 120, LONGEST = 2400;
	/** Ticks between two who come out of a ship, and from the opening of the dome to the lieutenants. */
	public static final int PACE = 9, CHIEFS = 90;
	/** Before a lieutenant who lost sight of everybody comes again. */
	public static final int BACK = 120;
	/** With nobody near for that long, it is over. Counted while the world runs only. */
	public static final int DESERTED = 2400;
	/** From the middle of the city: those who see the bars and the sky, and those for whom a city that holds counts. */
	public static final double SEES = 230, SHARED = 170;
	/** What the dome can take from them, what one blow takes from it, what it regains between two waves. */
	public static final float SHIELD = 600, BLOW = 0.8f, MENDS = 110;
	/** What the generator can take once they are in, what one blow takes from it. */
	public static final int GENERATOR = 80, BITE = 1;
	/** Part of its real reserve that the dome is always left with: only the one who counts here opens it. */
	public static final float LEAST = 0.16f;
	/** The section that opens: half its width, its height. */
	public static final float GAP = 9, ARCH = 13;
	private static final int FEW = 16, MORE = 8, MOST = 40;

	/** Ships: how many, how far from the middle of the city, how far to each side of its gate in degrees, and their fall in ticks. */
	public static final int SHIPS = 3, FALLS = 90;
	public static final double SHIP_FAR = 108, SHIP_SIDE = 40;

	/** The one that comes by itself: how far from a player, from their bed, from a dome; how many, how often. */
	public static final double RAID_NEAR = 44, RAID_WIDE = 20, RAID_APART = 160;
	public static final long RAID_REST = 72000;
	/** Asked once a minute for each player who may meet one: about once in five hours. */
	public static final int RAID_RARE = 300, RAID_SIZE = 7;

	private OutriderRules() {
	}

	private static double more(int players) {
		return 1 + 0.5 * (Math.max(1, players) - 1);
	}

	/** How many come. @param number from 1; past {@link #LAST}, those who go in */
	public static int wave(int number, int players) {
		return (int) Math.round((number > LAST ? LAST_ONES : WAVES[Math.max(1, number) - 1]) * more(players));
	}

	public static int raid(int players) {
		return (int) Math.round(RAID_SIZE * more(players));
	}

	/** How many may be there at once; fewer when the server already works hard. */
	public static int cap(int players, double tick) {
		int most = Math.min(MOST, FEW + MORE * (Math.max(1, players) - 1));
		return tick > 40 ? most / 2 : tick > 28 ? most * 3 / 4 : most;
	}

	/** What is left of the dome after a blow. The more there are to hold it, the more of them there are at it. */
	public static float struck(float shield, int players) {
		return Math.max(0, shield - BLOW / (float) more(players));
	}

	public static float mend(float shield) {
		return Math.min(SHIELD, shield + MENDS);
	}

	/** What the dome itself says it has left, 0 to 1: never so little that anything else would bring it down. */
	public static float shows(float shield) {
		return LEAST + (1 - LEAST) * Math.clamp(shield / SHIELD, 0f, 1f);
	}

	/** Whether the next wave comes: this one is down to its last, or drags on. */
	public static boolean over(int left, int clock) {
		return left <= 1 || clock >= LONGEST;
	}

	/** Whether the dome gives way now: it has nothing left, or it held as long as it had to. */
	public static boolean opens(Stage stage, float shield) {
		return stage == Stage.LAST || stage == Stage.WAVES && shield <= 0;
	}

	/** Whether that one goes for the generator once it is in, whoever is in the way: one out of three. */
	public static boolean digs(int number) {
		return number % 3 == 1;
	}

	/** Part of a bar that is full. */
	public static float bar(double left, double size) {
		return size <= 0 ? 0f : (float) Math.clamp(left / size, 0, 1);
	}

	/** Which way from the middle that ship comes down, in radians from the gate. */
	public static double ship(int number) {
		return Math.toRadians((number % 3 - 1) * SHIP_SIDE);
	}

	/** Where on the dome that one goes: spread over the side of the gate, never two in the same place. In radians from the gate. */
	public static double place(int id) {
		double part = id * 0.6180339887 % 1;
		return Math.toRadians((part - 0.5) * 104);
	}

	/** How high a ship that lands in that many ticks still is, in blocks. */
	public static double above(double ticks) {
		if (ticks <= 0) return 0;
		double t = ticks / FALLS;
		return 230 * t * (0.55 + 0.45 * t);
	}
}
