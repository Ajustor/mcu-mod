package com.mcumod.phases.phase3.morag;

import com.mcumod.phases.phase3.entity.Outworlder;
import com.mcumod.phases.phase3.morag.TempleWays.Place;
import com.mcumod.phases.story.entity.Trooper;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The numbers of Korath, what he does next, and when he comes to Morag and leaves it. No game class in here. */
public final class KorathRules {

	/**
	 * What he does, beside what every master of a place can do: the rifle goes to his back and the blades come out, or the other way round; he runs up
	 * to somebody; three cuts; he crouches, leaps, and stays on one knee. The numbers only travel, they are not saved.
	 */
	public static final int DRAW = 121, SLING = 122, CHASE = 123, SLASH = 124, CROUCH = 125, LEAP = 126, OPEN = 127;

	// ------------------------------------------------------------------------------------------------ the numbers

	public static final double HEALTH = 260, MORE = 0.6, SOLDIER = 24;
	/** Of his attacks, before what the difficulty makes of them; and of his soldiers. */
	public static final float SHOT = 5, CUT = 4, LAST_CUT = 6, LANDS = 8, SOLDIER_SHOT = 3, SOLDIER_BLOW = 3;
	/** On one knee he feels every blow more. What he can lose in a second stays the same. */
	public static final float EXPOSED = 1.25f;
	/** A burst: how many shots, from one to the next, and from when the aim of each no longer changes. */
	public static final int SHOTS = 4, SHOT_EVERY = 6, SHOT_SET = 4;
	/** The weapons change hands: about half a second. One is on his back, or in his hand, from that part of it on. */
	public static final int GESTURE = 12;
	/** When each of the three cuts lands, and when he is through with them. */
	public static final int[] CUTS = {8, 19, 32};
	public static final int CUTS_LAST = 43;
	public static final double REACH = 2.8, WIDE = 0.25;
	/** His leap: where he will land is set that long before he leaves, and he is in the air that long. */
	public static final int LEAP_SET = 5, AIR = 12;
	public static final double LEAPS = 11, LANDING = 3;
	/** How long he runs after somebody before he does something else. */
	public static final int CHASES = 70;
	/** The shield at his back: up that long, then down that long. What it takes before it breaks. */
	public static final int SHIELD_UP = 90, SHIELD_DOWN = 170;
	public static final float SHIELD = 45, SHIELD_HALF = 75;
	/** Whoever is that much higher is out of reach of his blades. */
	public static final double ALOFT = 3;
	private static final double NEAR = 6.5, FAR = 15;

	private KorathRules() {
	}

	/** Every player more makes him tougher, by a little less than one player's worth. */
	public static double health(int players) {
		return HEALTH * (1 + MORE * Math.max(0, players - 1));
	}

	public static int rest(boolean second) {
		return second ? 16 : 28;
	}

	/** Ticks the barrel shines before the first shot. */
	public static int aims(boolean second) {
		return second ? 20 : 26;
	}

	/** How long a burst takes, with the rifle up and down again. */
	public static int burst(boolean second) {
		return aims(second) + (SHOTS - 1) * SHOT_EVERY + 12;
	}

	/** Ticks he crouches before he leaps. */
	public static int crouches(boolean second) {
		return second ? 13 : 16;
	}

	/** Ticks on one knee: two to three seconds. */
	public static int open(boolean second) {
		return second ? 42 : 56;
	}

	/** When a shot of a burst leaves; -1 for the other ticks. */
	public static int shot(int clock, boolean second) {
		int into = clock - aims(second);
		return into >= 0 && into % SHOT_EVERY == 0 && into / SHOT_EVERY < SHOTS ? into / SHOT_EVERY : -1;
	}

	/** Whether he still follows whom he shoots at: not in the moment before each shot. */
	public static boolean follows(int clock, boolean second) {
		int into = clock - aims(second);
		return into < -SHOT_SET || into >= 0 && into % SHOT_EVERY < SHOT_EVERY - SHOT_SET;
	}

	/** Whether the shield at his back is up, that long after his implants lit up. */
	public static boolean shielded(int since) {
		return since >= 0 && since % (SHIELD_UP + SHIELD_DOWN) < SHIELD_UP;
	}

	/** Whether a cut lands there. @param away from him to their body, @param ahead 1 right in front of him, 0 beside him */
	public static boolean lands(double away, double ahead) {
		return away < 0.5 || away <= REACH && ahead > WIDE;
	}

	/**
	 * What he does next. With the rifle: two bursts from afar, or the blades as soon as one is near. With the blades: he runs up, cuts, leaps; then the
	 * rifle again, sooner or later.
	 *
	 * @param before  what he did last
	 * @param away    how far they are
	 * @param over    how much higher
	 * @param clear   whether nothing is in the way of a leap
	 * @param bursts  since he has had the rifle in hand
	 * @param leaps   since he has had the blades in hand
	 */
	public static int next(boolean blades, int before, double away, double over, boolean clear, int bursts, int leaps, boolean second) {
		boolean out = Math.abs(over) > ALOFT;
		if (!blades) return out || away > NEAR && bursts < 2 || away > FAR * 1.5 ? Trooper.AIM : DRAW;
		if (out || away > FAR || leaps >= (second ? 2 : 1) && before != CHASE && before != SLASH) return SLING;
		boolean leap = clear && away < LEAPS && away > 1.5;
		if (before == SLASH) return leap ? CROUCH : away > REACH ? CHASE : SLASH;
		if (away <= REACH) return SLASH;
		return before != CHASE ? CHASE : leap ? CROUCH : SLING;
	}

	// ------------------------------------------------------------------------------------------------ the grounds

	/** What he holds: the temple, its basin, the way along the shore and the place where ships come down. Not beyond. */
	public static boolean isInGrounds(double x, double y, double z) {
		if (y < 44 || y > 116) return false;
		boolean temple = x > -38 && x < 42 && z > -90 && z <= 0, basin = Math.abs(x) < 36 && z > 0 && z < 72;
		return temple || basin || MoragLand.path(x, z) < 9 || Math.hypot(x - MoragLand.LAND_X, z - MoragLand.LAND_Z) < MoragLand.PAD + 12;
	}

	/** In the rooms dug in the cliff. */
	public static boolean isInTemple(double x, double y, double z) {
		return x > -20 && x < 38 && z > -86 && z < MoragLand.FACE + 1 && y > 46 && y < 84;
	}

	// ------------------------------------------------------------------------------------------------ how they come

	/** How long the gate has to stay dry for those who come through it. */
	static final int TIME_TO_COME_IN = 1000;

	/** Places they may come from, the best first: in front of the gate if the sea leaves it alone for long enough, else along the shore. */
	public static List<Place> entrances(long time) {
		List<Place> all = new ArrayList<>();
		boolean dry = Tide.phase(time) == Tide.Phase.LOW && Tide.untilTurn(time) > TIME_TO_COME_IN;
		if (dry) all.addAll(List.of(Place.CAUSEWAY, Place.MIDDLE, Place.STEPS_FOOT));
		all.addAll(List.of(Place.DOOR, Place.SHORE_NORTH, Place.SHORE_1, Place.SHORE_2, Place.SHORE_3, Place.SHORE_4, Place.SHORE_5));
		return all;
	}

	/** Where they go when it is over: outside, the nearest of the places that are far from everybody. @param players where they are: x, y, z of each */
	public static Place exit(double x, double y, double z, List<double[]> players, int surface) {
		double[] far = TempleWays.far(TempleWays.near(x, y, z), surface);
		Place best = null;
		double least = Double.MAX_VALUE;
		for (Place one : Place.values()) {
			if (!one.outside || one.isWet(surface)) continue;
			double near = players.stream().mapToDouble(p -> one.away(p[0], p[1], p[2])).min().orElse(99);
			// Past somebody is no way to run away.
			double cost = far[one.ordinal()] + Math.max(0, 40 - near) * 6;
			if (cost < least) {
				least = cost;
				best = one;
			}
		}
		return best;
	}

	/** Where all of it stands. */
	public enum Stage {
		/** Nobody is there. */
		AWAY,
		/** Engines are heard; they are put down outside as soon as nobody would see it. */
		LANDS,
		/** They walk in. */
		COMES,
		FIGHT,
		/** They go back where they came from: everybody has left, or he has fallen. */
		LEAVES;

		static Stage of(String name) {
			for (Stage one : values()) if (one.word().equals(name)) return one;
			return AWAY;
		}

		String word() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Ticks of engines before they are there, without anybody before they go, and at most on their way in before he fights as well. */
	public static final int ENGINES = 110, DESERTED = 200, COMES_IN = 1600;
	public static final int SOLDIERS = 4, SECOND_GROUP = 3;
	/** From how far he speaks, when nothing is between them. */
	public static final double SPEAKS = 20;

	/**
	 * Whether they come now.
	 *
	 * @param beaten in this world, once and for all
	 * @param taken  somebody has just taken the Orb from its stand
	 * @param sought it was taken before, and he has not had it: he is after it
	 * @param holder somebody who has it is on the grounds
	 * @param seeker somebody is in the temple, and it lies there
	 */
	public static boolean comes(boolean beaten, boolean taken, boolean sought, boolean holder, boolean seeker) {
		return !beaten && (taken || sought && (holder || seeker));
	}

	public static Stage after(Stage now, int clock, boolean anybody, int deserted, boolean met, int left) {
		return switch (now) {
			case AWAY, LANDS -> now;
			case COMES -> deserted >= DESERTED ? Stage.LEAVES : met || clock >= COMES_IN ? Stage.FIGHT : now;
			case FIGHT -> deserted >= DESERTED ? Stage.LEAVES : now;
			case LEAVES -> left == 0 ? Stage.AWAY : now;
		};
	}

	/** So that nobody takes one of his for one of another boss. */
	public static boolean isGesture(int action) {
		return action == DRAW || action == SLING;
	}

	/** Not to be cut short: one would see him jump. */
	static boolean isWhole(int action) {
		return isGesture(action) || action == LEAP || action == Outworlder.STRIKE;
	}
}
