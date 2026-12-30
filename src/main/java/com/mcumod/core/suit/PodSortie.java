package com.mcumod.core.suit;

/**
 * What the pod of a ramp is doing, from the moment it is called until its clamps are shut on it again. It only says when things happen: the
 * suit itself is in the ramp until {@link Step#DELIVER}, and again from {@link Step#STORE} on, so whatever cuts this short loses nothing. No
 * Minecraft types, unit-tested.
 */
public final class PodSortie {

	public enum Phase {
		/** On its ramp, or simply taken to be. */
		HOME,
		/** In full view, to its owner, with the suit in it. */
		BRINGS,
		/** They have begun to fall on the way: it leaves its path, and catches up with them. */
		DIVES,
		/** Around somebody: a carrier has taken over what is seen of it. */
		SERVES,
		/** Up and out of sight; somewhere up there; back down from there. */
		LEAVES, AFAR, DOWN,
		/** Empty, to whoever has its suit on. */
		FETCHES,
		/** Back to its ramp from wherever it is seen. */
		RETURNS;

		/** Shown to be away from its ramp, or about to be. */
		public boolean isOut() {
			return this != HOME;
		}
	}

	/** What the ramp has to do in the world after a tick. */
	public enum Step {
		NONE,
		/** The arrival begins: the suit leaves the ramp for it. */
		DELIVER,
		/** The pod is over whoever has the suit on: it comes off, into the ramp. */
		STORE,
		/** On its ramp again. */
		LANDED
	}

	/** What it can see of the world, asked only when it matters. */
	public interface Sight {

		/** Whoever it goes to can still be reached, and for the empty one, still has its suit. */
		boolean isThere();

		/** They fall, long enough for it to shut on them before the ground. */
		boolean isFalling();

		/** Their fall is long enough for all of that to begin in so many ticks only. */
		boolean falls(int ticks);

		/** Ticks for it to catch up with them in that fall, from where it is, see {@link PodFlight#dive}; 0 when the ground is too near. */
		int dive();

		/** The carrier still shows it. */
		boolean isCarried();

		/** Ticks home from where it is now, see {@link PodFlight#crossing}; 0 when that is out of sight, never on its way. */
		int crossing();
	}

	/** Ticks it stays up there at least before it comes back. */
	public static final int PAUSE = 100;

	private Phase phase = Phase.HOME;
	/** Since it began; for RETURNS and DOWN, what is left. */
	private int ticks;
	private int crossing;

	public Phase phase() {
		return phase;
	}

	/** On the clock of {@link PodLaunch}: up to leave its ramp, down to come back to it. */
	public int ticks() {
		return ticks;
	}

	/** Ticks between above its ramp and whoever it goes to, or comes from. */
	public int crossing() {
		return crossing;
	}

	/** For whoever looks: as it was told. */
	public void set(Phase phase, int ticks, int crossing) {
		this.phase = phase;
		this.ticks = ticks;
		this.crossing = crossing;
	}

	/** What a ramp that was not loaded comes back as. */
	public void stop() {
		set(Phase.HOME, 0, 0);
	}

	public void brings(int crossing) {
		set(Phase.BRINGS, 0, crossing);
	}

	public void fetches(int crossing) {
		set(Phase.FETCHES, 0, crossing);
	}

	public void leaves() {
		set(Phase.LEAVES, 0, 0);
	}

	/** Its owner comes and goes: up to there on the same path. */
	private void home(int crossing) {
		boolean near = (phase == Phase.BRINGS || phase == Phase.FETCHES) && ticks <= PodLaunch.CLEAR;
		if (near) set(Phase.RETURNS, ticks, 0);
		else if (crossing > 0) set(Phase.RETURNS, PodLaunch.CLEAR + crossing, crossing);
		else set(Phase.AFAR, 0, 0);
	}

	/** Goes home from where it is, whatever it was about to do. */
	public void turnBack(Sight sight) {
		if (phase == Phase.DIVES) home(sight.crossing());
		else if (phase == Phase.BRINGS || phase == Phase.FETCHES) home(ticks <= PodLaunch.CLEAR ? 0 : sight.crossing());
	}

	public Step tick(Sight sight) {
		switch (phase) {
			case HOME -> {
				return Step.NONE;
			}
			case BRINGS, FETCHES -> {
				boolean brings = phase == Phase.BRINGS;
				if (!sight.isThere()) {
					turnBack(sight);
					return Step.NONE;
				}
				if (brings && sight.isFalling()) { // the ground would come first
					if (ticks <= PodLaunch.LIFT && sight.falls(PodLaunch.LIFT + 1 - ticks)) { // its ramp lets go of it first
						ticks++;
						return Step.NONE;
					}
					if (ticks <= PodLaunch.LIFT) { // no time for that: as when it is called in a fall
						set(Phase.LEAVES, ticks, 0);
						return Step.DELIVER;
					}
					int dive = sight.dive();
					set(dive > 0 ? Phase.DIVES : Phase.SERVES, 0, dive > 0 ? dive : crossing);
					return dive > 0 ? Step.NONE : Step.DELIVER;
				}
				if (++ticks < PodLaunch.CLEAR + crossing) return Step.NONE;
				set(Phase.SERVES, 0, crossing);
				return brings ? Step.DELIVER : Step.STORE;
			}
			case DIVES -> {
				if (!sight.isThere()) {
					turnBack(sight);
					return Step.NONE;
				}
				if (++ticks < crossing) return Step.NONE;
				set(Phase.SERVES, 0, crossing);
				return Step.DELIVER;
			}
			case SERVES -> {
				ticks++;
				if (!sight.isCarried()) home(sight.crossing());
			}
			case LEAVES -> {
				if (++ticks >= PodFlight.AWAY) set(Phase.AFAR, 0, 0);
			}
			case AFAR -> {
				if (++ticks >= PAUSE && !sight.isCarried()) set(Phase.DOWN, PodFlight.AWAY, 0);
			}
			case RETURNS, DOWN -> {
				if (--ticks > 0) return Step.NONE;
				stop();
				return Step.LANDED;
			}
		}
		return Step.NONE;
	}

	/** For whoever looks: only the clock, which stops where it has to be told what comes next. */
	public void follow() {
		switch (phase) {
			case RETURNS, DOWN -> ticks = Math.max(0, ticks - 1);
			case LEAVES -> ticks = Math.min(PodFlight.AWAY, ticks + 1);
			case HOME -> {
			}
			default -> ticks++;
		}
	}
}
