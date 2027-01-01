package com.mcumod.phases.stark;

import com.mcumod.core.progression.ArcReactor;
import com.mcumod.core.suit.SuitPart;
import java.util.function.BooleanSupplier;

/** Every number of the current Stark machines make and use, in FE. */
public final class StarkPower {

	/**
	 * What a reactor gives in a generator.
	 *
	 * @param rate  each tick
	 * @param ingot ticks an ingot of palladium lasts, 0 when it needs none
	 */
	public record Output(long rate, int ingot) {

		/** What the generator holds, for those who come and take it. */
		public long capacity() {
			return rate * 4;
		}

		/**
		 * A tick of work: all or nothing, so that palladium only goes as fast as the current is taken.
		 *
		 * @param burn uses palladium for a tick, false if there is none
		 * @return what is added to {@code stored}
		 */
		public long make(long stored, BooleanSupplier burn) {
			return stored + rate <= capacity() && burn.getAsBoolean() ? rate : 0;
		}
	}

	/** Null without a reactor. */
	public static Output of(ArcReactor reactor) {
		return reactor == null ? null : switch (reactor) {
			case PALLADIUM -> new Output(40, 20 * 60 * 10);
			case REFINED -> new Output(120, 20 * 60 * 20);
			case NEW_ELEMENT -> new Output(480, 0);
			case NANOTECH -> new Output(1920, 0);
		};
	}

	/** Each tick, for a whole network. */
	public static final long CABLE_LIMIT = 2000;

	public static final long PLATFORM_CAPACITY = 20_000;
	/** For each piece put on. */
	public static final long PLATFORM_PIECE = 2000;

	/** What a suit-up platform still lacks to put those pieces on, 0 if it has enough. */
	public static long platformLacks(int pieces, long stored) {
		return Math.max(0, pieces * PLATFORM_PIECE - stored);
	}

	/** The production line of suits, each tick: 20,000 for a piece, ten times what it takes to put one on. */
	public static final long LINE_RATE = 50;
	public static final long LINE_CAPACITY = 20_000;

	/** Stopped, or between two pieces, it waits for two seconds of work. */
	public static boolean lineRuns(boolean running, long stored) {
		return stored >= (running ? LINE_RATE : LINE_RATE * 40);
	}

	/** The workshop of a base, each tick it works. */
	public static final long WORKSHOP_RATE = 20;
	public static final long WORKSHOP_CAPACITY = 8000;

	public static boolean workshopRuns(boolean running, long stored) {
		return stored >= (running ? WORKSHOP_RATE : WORKSHOP_RATE * 20);
	}

	public static final long COMPRESSOR_CAPACITY = 4000;
	/** Each tick, while it fills a bottle. */
	public static final long COMPRESSOR_RATE = 20;

	/** Stopped, it waits for half a second of work, or it would start and stop all the time on a trickle. */
	public static boolean compressorRuns(boolean running, long stored) {
		return stored >= (running ? COMPRESSOR_RATE : COMPRESSOR_RATE * 10);
	}

	/** Each tick, at most. */
	public static final long ACCELERATOR_RATE = 200;
	/** For one new element. */
	public static final long ACCELERATOR_TOTAL = 200_000;

	/** A JARVIS server, each tick; then what it holds, besides the reserve it lives on without current. */
	public static final long JARVIS_RATE = 10;
	public static final long JARVIS_CAPACITY = 400;

	public static final long STATION_CAPACITY = 20_000;
	/** Into the suit, each tick at most. */
	public static final long STATION_RATE = 400;

	/** What a suit holds. */
	public static final long SUIT_CAPACITY = 200_000;

	/** What the reactor in a suit gives its battery, each tick, while nobody wears it or somebody it was lent to. It never runs out. 0 without one. */
	public static long regain(ArcReactor inSuit) {
		return inSuit == null ? 0 : switch (inSuit) {
			case PALLADIUM -> 2;
			case REFINED -> 5;
			case NEW_ELEMENT -> 12;
			case NANOTECH -> 25;
		};
	}

	/** While its owner wears it: from the best of the two, full in 10 minutes, 5, 2 and a half, 1. @param own the one in their chest, or null */
	public static long regain(ArcReactor own, ArcReactor inSuit) {
		ArcReactor best = ArcReactor.best(own, inSuit);
		return best == null ? 0 : switch (best) {
			case PALLADIUM -> 17;
			case REFINED -> 34;
			case NEW_ELEMENT -> 68;
			case NANOTECH -> 170;
		};
	}

	/** Out of power, one with a reactor waits for that part of its charge, or it would go out again at once. */
	public static final float SUIT_RELIGHT = 0.1f;

	/** Whether one that went out starts again. */
	public static boolean relights(ArcReactor inSuit, long charge) {
		return charge > 0 && (inSuit == null || charge >= SUIT_RELIGHT * SUIT_CAPACITY);
	}

	/** Too low to fight or to fly. @param before it was already: with a reactor, it rests until there is something to start again with */
	public static boolean isLow(ArcReactor inSuit, boolean before, long charge) {
		return charge < (before && inSuit != null ? SUIT_RELIGHT : SUIT_CRITICAL) * SUIT_CAPACITY;
	}

	/** Each tick, on its own: standing guard, flying, fighting. */
	public static final long SUIT_GUARD = 1;
	public static final long SUIT_FLIGHT = 4;
	public static final long SUIT_FIGHT = 2;
	/** For each shot it fires on its own. */
	public static final long SUIT_SHOT = 40;
	/** Around somebody it protects: each tick, then for each point of energy their weapons and flight cost. */
	public static final long SUIT_WARD = 2;
	public static final long SUIT_WARD_ENERGY = 10;
	/** To come when called, then for each block of the way. */
	public static final long SUIT_CALL = 1000;
	public static final long SUIT_CALL_BLOCK = 10;
	/** Parts of its charge at which whoever it protects is warned. */
	public static final float SUIT_LOW = 0.2f;
	public static final float SUIT_CRITICAL = 0.05f;

	/** How full the gauge of its wearer is once in: as the suit they step into, unless that one is low. Both between 0 and 1. */
	public static float entering(float gauge, float suit) {
		return suit > SUIT_LOW ? Math.max(gauge, suit) : gauge;
	}

	/** What that takes out of the suit, which always keeps enough to go home. @param points of the gauge @param worth how many of the first reactor each of them is */
	public static long entered(long charge, float points, float worth) {
		return Math.clamp((long) Math.ceil(points * worth * SUIT_WARD_ENERGY), 0, Math.max(0, charge - (long) (SUIT_LOW * SUIT_CAPACITY)));
	}

	/** What coming from that far takes out of a suit. */
	public static long call(double blocks) {
		return SUIT_CALL + SUIT_CALL_BLOCK * (long) Math.ceil(blocks);
	}

	/** What some of its parts cost when they come on their own: their share of it. */
	public static long call(double blocks, int parts) {
		return Math.ceilDiv(call(blocks) * parts, SuitPart.values().length);
	}

	/** Out of a hundred. Only a full one says 100, and only an empty one 0. */
	public static int percent(long charge, long capacity) {
		return charge <= 0 ? 0 : charge >= capacity ? 100 : (int) Math.clamp(charge * 100 / capacity, 1, 99);
	}

	/** The first whole percentage that is enough for a cost: always more than what is shown of a charge that is not. */
	public static int needed(long cost, long capacity) {
		return (int) (Math.max(cost * 100 / capacity, 1) + 1);
	}

	/** What a comparator reads next to a station: 0 without a suit, 1 for an empty one, 15 for a full one. */
	public static int signal(boolean suit, long charge, long capacity) {
		return suit ? 1 + (int) (14 * Math.clamp(charge, 0, capacity) / capacity) : 0;
	}

	private StarkPower() {
	}
}
