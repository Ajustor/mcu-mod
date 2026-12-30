package com.mcumod.core.suit;

/**
 * The way of a suit from its station to its owner, or back, tick by tick. No Minecraft types, unit-tested.
 *
 * <p>Anti-duplication rule, the same as the suit-up platform's: pieces are moved, never copied, and only on two ticks. Until
 * {@link Step#TAKE} they are in the station; from then on nowhere but in the saved record of the trip; and out of it, into the
 * world or into a station, on {@link Step#LAND} or {@link Step#PARK}. Whatever stops it in between leaves them in one place.
 *
 * <p>A suit that comes apart makes as many trips as it has parts: none of them knows about the others, and each can end elsewhere.
 */
public final class TripSequence {

	public enum Phase {
		/** The station is being loaded, and still has the pieces. */
		FETCH,
		/** High up, on its way to its owner or looking for room next to them. */
		COMING,
		/** Comes down where there is some. */
		LANDING,
		/** On its way to a station. */
		RETURNING,
		/** Comes down onto it. */
		PARKING,
		/** Its owner has no station free: it waits for one. */
		WAITING;

		/** The record of the trip has them. */
		public boolean hasPieces() {
			return this != FETCH;
		}

		/** Its owner will get it, unless something happens. */
		public boolean isComing() {
			return this == FETCH || this == COMING || this == LANDING;
		}
	}

	/** What the trip has to do in the world after a tick. */
	public enum Step {
		NONE, TAKE, GIVE_UP,
		/** Start being seen, on the way down. */
		DESCEND,
		/** Give up coming down. */
		CLIMB,
		LAND, PARK
	}

	/** What it can see of the world, asked only when it matters. */
	public interface Sight {

		/** Alive, connected and in the same dimension. */
		boolean isOwnerThere();

		/** The land of the station can be looked at. Asking keeps it loaded a little longer. */
		boolean isStationLoaded();

		/** The station can take the suit, for all that is known. */
		boolean isStationFree();

		/** Picks another one that can. */
		boolean findStation();

		/** There is room to stand next to the owner; that place is kept until the next time it is asked. */
		boolean findRoom();

		/** There still is, where that was. */
		boolean isRoomFree();
	}

	/** Ticks it is seen coming down; that a station may take to load; that an owner may be gone; that they may leave no room. */
	public static final int DESCENT = SuitMotion.DESCENT, LOADING = 600, ABSENCE = 200, PATIENCE = 600;
	private static final int RETRY = 20, LOOK = 10;

	/** Its pieces fly to their owner one by one, and need no room to land. */
	private boolean inPieces;
	private Phase phase;
	private int ticks;
	/** Ticks to spend out of sight. */
	private int way;
	/** Ticks it stays in its station once that is loaded: several of them do not leave together. */
	private int rest;
	/** It is seen all the way: the station is close by. */
	private boolean across;
	/** Ticks without its owner, then without room next to them. */
	private int missing, late;

	private TripSequence(Phase phase, boolean inPieces, int way) {
		this.phase = phase;
		this.inPieces = inPieces;
		this.way = way;
	}

	/** To an owner who calls. */
	public static TripSequence call(boolean inPieces) {
		return new TripSequence(Phase.FETCH, inPieces, 0);
	}

	/** The same, but not at once. */
	public TripSequence after(int ticks) {
		rest = ticks;
		return this;
	}

	/** To its owner, with its pieces: a part that has just left its station. */
	public static TripSequence come(boolean inPieces, int way) {
		return new TripSequence(Phase.COMING, inPieces, way);
	}

	/** Back to a station, from where it stands. */
	public static TripSequence send(boolean inPieces, int way) {
		return new TripSequence(Phase.RETURNING, inPieces, way);
	}

	/** The same, straight to a station close by: it takes its place there as soon as it reaches it. */
	public static TripSequence cross(boolean inPieces, int ticks) {
		TripSequence trip = send(inPieces, ticks);
		trip.across = true;
		return trip;
	}

	/** Saved with its pieces: before that there was nothing to save. What comes down is only a picture: it does that part again. */
	public static TripSequence restore(Phase phase, boolean inPieces, int left) {
		return new TripSequence(phase == Phase.LANDING ? Phase.COMING : phase == Phase.PARKING ? Phase.RETURNING : phase, inPieces, left);
	}

	/** Ticks out of sight of a suit that goes that far. */
	public static int way(double blocks) {
		return (int) Math.clamp(20 + blocks / 10, 20, 100);
	}

	public Phase phase() {
		return phase;
	}

	/** What is left of the time out of sight. */
	public int left() {
		return Math.max(0, way - ticks);
	}

	private void go(Phase next, int way) {
		phase = next;
		across = false;
		ticks = 0;
		this.way = way;
	}

	/** The pieces have just left the station. */
	public void took(int way) {
		go(Phase.COMING, way);
	}

	/** Called while it was going back, or waiting. */
	public void recall(int way) {
		missing = late = 0;
		go(Phase.COMING, way);
	}

	/** All of them at once, after all: they need the room of a whole suit. */
	public void together() {
		inPieces = false;
	}

	/** Nobody waits for it any more. */
	public void turnBack() {
		go(Phase.RETURNING, 0);
	}

	/** What it was told to do could not be done, and it still has its pieces. */
	public void missed() {
		go(phase.isComing() ? Phase.COMING : Phase.RETURNING, 0);
	}

	public Step tick(Sight sight) {
		ticks++;
		return switch (phase) {
			case FETCH -> !sight.isOwnerThere() || ticks > LOADING ? Step.GIVE_UP : sight.isStationLoaded() && ticks > rest ? Step.TAKE : Step.NONE;
			case COMING -> coming(sight);
			case LANDING -> landing(sight);
			case RETURNING -> returning(sight);
			case PARKING -> parking(sight);
			case WAITING -> {
				if (ticks % RETRY == 0 && sight.findStation()) go(Phase.RETURNING, 0);
				yield Step.NONE;
			}
		};
	}

	private Step coming(Sight sight) {
		if (!sight.isOwnerThere()) {
			if (++missing > ABSENCE) go(Phase.RETURNING, 0);
			return Step.NONE;
		}
		missing = 0;
		if (ticks < way) return Step.NONE;
		if (inPieces) return Step.LAND;
		if (late++ % LOOK == 0 && sight.findRoom()) {
			go(Phase.LANDING, 0);
			return Step.DESCEND;
		}
		if (late > PATIENCE) go(Phase.RETURNING, 0);
		return Step.NONE;
	}

	private Step landing(Sight sight) {
		if (!sight.isOwnerThere() || !sight.isRoomFree()) {
			go(Phase.COMING, 0);
			return Step.CLIMB;
		}
		return ticks < DESCENT ? Step.NONE : Step.LAND;
	}

	private Step returning(Sight sight) {
		if (!sight.isStationFree()) {
			boolean seen = across, another = sight.findStation();
			across = false;
			if (!another) go(Phase.WAITING, 0);
			if (seen) return Step.CLIMB;
			if (!another) return Step.NONE;
		}
		if (ticks < way || !sight.isStationLoaded()) return Step.NONE;
		if (!sight.isStationFree()) return Step.NONE; // it can be looked at now, and is not what was thought: another one next time
		if (across) return Step.PARK;
		go(Phase.PARKING, 0);
		return Step.DESCEND;
	}

	private Step parking(Sight sight) {
		if (!sight.isStationLoaded() || !sight.isStationFree()) {
			go(Phase.RETURNING, 0);
			return Step.CLIMB;
		}
		return ticks < DESCENT ? Step.NONE : Step.PARK;
	}
}
