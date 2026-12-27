package com.mcumod.phases.dormammu;

/** The figures of a dark breach, and nothing of the game: how long, how many, and when it moves on. */
public final class BreachRules {

	/** Saved by name. */
	public enum Stage {
		/** Announced: the sky stains, the veins begin to run. */
		NOTICE,
		/** Three anchors hold it open, each with those who guard it. */
		OPEN,
		/** Closed or left: the stain goes. */
		CLOSING;

		/** Ticks before the next, 0 when something else than time decides. */
		public int lasts() {
			return switch (this) {
				case NOTICE -> 200;
				case CLOSING -> 120;
				default -> 0;
			};
		}

		public static Stage of(String name) {
			for (Stage one : values()) if (one.name().equalsIgnoreCase(name)) return one;
			return CLOSING; // from a version that knows better: nothing of it stays
		}
	}

	/** Why it is there. Saved by name. */
	public enum Cause {
		/** Kaecilius wants the Sanctum. */
		SANCTUM,
		/** Somebody broke a seal. */
		SEAL,
		/** Nobody called it: Kaecilius is not behind that one. */
		WILD;

		public static Cause of(String name) {
			for (Cause one : values()) if (one.name().equalsIgnoreCase(name)) return one;
			return WILD;
		}
	}

	public static final int ANCHORS = 3;
	/** Points of an anchor nobody guards any more. */
	public static final int ANCHOR = 24;
	/** How far from the middle they are. */
	public static final double NEAREST = 11, FARTHEST = 19;
	/** Ticks between two who come out of the same rift, and before another comes to guard one that is still open. */
	public static final int PACE = 24, AGAIN = 700;
	/** With nobody near for that long, it is over. */
	public static final int DESERTED = 2400;
	public static final double THERE = 160, SEES = 96, SHARED = 80;
	/** Those nobody called: this far from every player and from where the world begins. */
	public static final double APART = 100, SPAWN = 200;
	public static final long REST = 96000;
	/** Asked once a minute for each player who may meet one. */
	public static final int RARE = 400;
	private static final int MOST = 24;

	private BreachRules() {
	}

	/** Who guards one anchor at first: some with a blade, one who throws. */
	public static int guards(int players) {
		return Math.min(MOST / ANCHORS, 3 + (Math.max(1, players) - 1));
	}

	/** Whether that one of them throws. */
	public static boolean isAdept(int number) {
		return number % 3 == 2;
	}

	/** Whether another guard comes: only to an anchor that is still open and that nobody guards, after a while. */
	public static boolean reinforces(int guards, int bare) {
		return guards == 0 && bare > 0 && bare % AGAIN == 0;
	}

	/** Part of the bar that is full: what is left of the three. */
	public static float bar(int... left) {
		int sum = 0;
		for (int one : left) sum += Math.clamp(one, 0, ANCHOR);
		return Math.clamp(sum / (float) (ANCHOR * ANCHORS), 0f, 1f);
	}

	/** How far the veins have run, from 0 to 1. */
	public static float spread(Stage stage, double since) {
		return switch (stage) {
			case NOTICE -> smooth(since / Stage.NOTICE.lasts()) * 0.45f;
			case OPEN -> 0.45f + 0.55f * smooth(since / 500);
			case CLOSING -> 1 - smooth(since / (Stage.CLOSING.lasts() * 0.8));
		};
	}

	/** How much of the sky is stained, from 0 to 1. */
	public static float stain(Stage stage, double since) {
		return switch (stage) {
			case NOTICE -> smooth(since / Stage.NOTICE.lasts());
			case OPEN -> 1;
			case CLOSING -> 1 - smooth(since / Stage.CLOSING.lasts());
		};
	}

	private static float smooth(double x) {
		float c = (float) Math.clamp(x, 0, 1);
		return c * c * (3 - 2 * c);
	}
}
