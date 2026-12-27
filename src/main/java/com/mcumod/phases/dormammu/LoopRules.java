package com.mcumod.phases.dormammu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The loop Dormammu is caught in, as pure figures: no game class here. What he does is worked out from one number, so that it is the
 * very same each time the loop starts again, and so that both sides see it alike. Places are given from the middle of the islet,
 * height from its ground.
 */
public final class LoopRules {

	/** Saved by name. */
	public enum Phase {
		/** The face comes out of the dark. */
		WAKING,
		/** He strikes, in the order he always does. */
		LOOP,
		/** Time runs back to where the loop starts. */
		REWIND,
		/** He has had enough: somebody has to come and tell him the terms. */
		BARGAIN,
		/** He keeps his word, and goes. */
		GONE;

		/** Ticks before the next, 0 when something else than time decides. */
		public int lasts() {
			return switch (this) {
				case WAKING -> 200;
				case LOOP -> LENGTH;
				case REWIND -> 44;
				default -> 0;
			};
		}

		public static Phase of(String name) {
			for (Phase one : values()) if (one.name().equalsIgnoreCase(name)) return one;
			return GONE; // from a version that knows better: nobody is held there
		}
	}

	/** Every one of them is seen on the ground before it burns. */
	public enum Kind {
		/** Spikes under the rock, in circles. */
		SPIKES(40, 8),
		/** His eyes, along a line that crosses the islet: one jumps over it. */
		GAZE(36, 36),
		/** His breath, on one half of the islet. */
		BREATH(50, 20),
		/** His hand closes: only the middle is spared, or only the edge. */
		GRIP(44, 14);

		public final int sign, burns;

		Kind(int sign, int burns) {
			this.sign = sign;
			this.burns = burns;
		}
	}

	/** Of the rock one stands on, of what is safe or not when his hand closes, and of one circle of spikes. */
	public static final double RADIUS = 18, INNER = 6.5, OUTER = 9.5, SPIKE = 2.5;
	/** How high the line of his gaze and the tip of a spike reach. */
	public static final double GAZE_HIGH = 0.95, SPIKE_HIGH = 3, GAZE_WIDE = 0.75;
	private static final int BEATS = 10, FIRST = 80, PACE = 92, HURRIED = 82, SPIKES = 11;
	/** For how long one sees everything close in, at the end of it. */
	public static final int CLOSES = 70;
	/** Ticks a loop lasts: whoever holds until then is swallowed with everything else, and starts again too. */
	public static final int LENGTH = FIRST + 5 * PACE + 4 * HURRIED + 90 + CLOSES;

	/** What ties him to the world: how many show in one loop, how near one has to come, how high above the ground they are. */
	public static final int NODES = 5;
	public static final double TOUCH = 1.8, NODE_HIGH = 1.2;

	/** How weary he has to be, and after how many loops at the earliest. */
	public static final int WEARY = 100, FEWEST = 3;
	private static final int PER_LOOP = 6, HELD = 4, PER_NODE = 5;

	/** Part of a life one blow takes, whoever one is, and never less than that many points. */
	public static final float BLOW = 0.42f, LEAST = 7f;

	/** How long somebody stands in the circle for him to accept. */
	public static final int TERMS = 50;
	public static final double CIRCLE = 3;

	private LoopRules() {
	}

	/**
	 * One blow.
	 *
	 * @param at   tick of the loop at which it is announced
	 * @param turn which way: a quarter turn from the north each
	 * @param seed of the places it strikes
	 */
	public record Beat(Kind kind, int at, int turn, long seed) {

		public int burnsAt() {
			return at + kind.sign;
		}

		public int over() {
			return burnsAt() + kind.burns;
		}

		public boolean isSeen(double tick) {
			return tick >= at && tick < over();
		}

		public boolean isBurning(double tick) {
			return tick >= burnsAt() && tick < over();
		}

		/** How near the blow is, from 0 to 1. */
		public float ripe(double tick) {
			return (float) Math.clamp((tick - at) / kind.sign, 0, 1);
		}

		/** Along the way it goes. */
		public double along(double x, double z) {
			return switch (turn & 3) {
				case 0 -> z;
				case 1 -> -x;
				case 2 -> -z;
				default -> x;
			};
		}

		/** Where the line of his gaze is by then. */
		public double line(double tick) {
			return -RADIUS - 1 + (2 * RADIUS + 2) * (tick - burnsAt()) / kind.burns;
		}

		/** Whether that place is one it strikes, sooner or later. */
		public boolean strikes(double x, double z) {
			double far = Math.hypot(x, z);
			return switch (kind) {
				case SPIKES -> circles().stream().anyMatch(c -> Math.hypot(c[0] - x, c[1] - z) < SPIKE);
				case GAZE -> true;
				case BREATH -> along(x, z) > 0;
				case GRIP -> isTight() ? far > INNER : far < OUTER;
			};
		}

		/** Whether somebody whose feet are there is struck at that tick. */
		public boolean hits(double tick, double x, double y, double z) {
			if (!isBurning(tick) || y < -2) return false;
			return switch (kind) {
				case SPIKES -> y < SPIKE_HIGH && strikes(x, z);
				case GAZE -> y < GAZE_HIGH && Math.abs(along(x, z) - line(tick)) < GAZE_WIDE;
				default -> strikes(x, z);
			};
		}

		/** Only the middle is spared. */
		public boolean isTight() {
			return (turn & 1) == 0;
		}

		/** Middles of the circles of spikes. */
		public List<double[]> circles() {
			Random random = new Random(seed);
			List<double[]> out = new ArrayList<>(SPIKES);
			for (int tries = 0; out.size() < SPIKES && tries < 400; tries++) {
				double angle = random.nextDouble() * Math.PI * 2, far = Math.sqrt(random.nextDouble()) * (RADIUS - 1.5);
				double x = Math.cos(angle) * far, z = Math.sin(angle) * far;
				if (out.stream().noneMatch(c -> Math.hypot(c[0] - x, c[1] - z) < SPIKE * 2 + 1.3)) out.add(new double[]{x, z});
			}
			return out;
		}
	}

	/** Everything he does in one loop, in order. The same number always gives the same loop. */
	public static List<Beat> script(long seed) {
		Random random = new Random(seed * 0x9E3779B97F4A7C15L + 7);
		List<Kind> kinds = new ArrayList<>();
		while (kinds.size() < BEATS) {
			List<Kind> bag = new ArrayList<>(List.of(Kind.values()));
			Collections.shuffle(bag, random);
			if (!kinds.isEmpty() && bag.getFirst() == kinds.getLast()) Collections.swap(bag, 0, 1 + random.nextInt(bag.size() - 1));
			kinds.addAll(bag);
		}
		List<Beat> out = new ArrayList<>(BEATS);
		int at = FIRST;
		for (int i = 0; i < BEATS; i++) {
			out.add(new Beat(kinds.get(i), at, random.nextInt(4), random.nextLong()));
			at += i < 5 ? PACE : HURRIED;
		}
		return out;
	}

	/** Where that one is: x and z. They stand apart, all around the islet. */
	public static double[] node(long seed, int number) {
		Random random = new Random(seed ^ 0x5DEECE66DL);
		double from = random.nextDouble() * Math.PI * 2;
		int step = random.nextBoolean() ? 2 : 3; // never the neighbour of the one before
		double angle = from + number * step * Math.PI * 2 / NODES, far = 12.5 + number % 2 * 1.5;
		return new double[]{Math.cos(angle) * far, Math.sin(angle) * far};
	}

	/** Tick of the loop at which that one shows, until the loop is over. */
	public static int shows(int number) {
		return FIRST + PACE - 14 + number * (PACE + HURRIED - 8);
	}

	public static boolean isShown(int number, double tick) {
		return tick >= shows(number) && tick < LENGTH;
	}

	public static boolean touches(long seed, int number, double x, double y, double z) {
		double[] at = node(seed, number);
		return Math.hypot(at[0] - x, at[1] - z) < TOUCH && y > -1.5 && y < 4;
	}

	/** He is that much wearier at the end of a loop, more so when they held for long: whoever only dies gets there too. */
	public static int loopTires(int held) {
		return PER_LOOP + Math.round(HELD * Math.clamp(held / (float) LENGTH, 0f, 1f));
	}

	public static int nodeTires() {
		return PER_NODE;
	}

	public static boolean gives(int weary, int loops) {
		return weary >= WEARY && loops >= FEWEST;
	}

	/** The most loops it can ever take, for somebody who dies the moment each of them begins. */
	public static int most() {
		return Math.ceilDiv(WEARY, PER_LOOP);
	}

	public static float blow(float life) {
		return Math.max(LEAST, life * BLOW);
	}

	/** Everything closes in, at the end: from 0 to 1. */
	public static float closing(double tick) {
		return (float) Math.clamp((tick - (LENGTH - CLOSES)) / CLOSES, 0, 1);
	}
}
