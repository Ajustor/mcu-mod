package com.mcumod.phases.phase3.svartalfheim;

/** When Malekith comes, stays and goes. No game class here. */
final class WatchRules {

	enum Stage {
		/** Their ship comes, and they come down from it. */
		COMES,
		FIGHT,
		/** He is dead: the Aether goes back, those who are left go away. */
		FALLEN,
		/** Nobody is there any more: he takes everybody back up. */
		LEAVES
	}

	/** What happens to it now. */
	enum Next {
		STAY, FIGHT, LEAVE,
		/** Over at once: nobody is there to see, or nothing is left to see. */
		VANISH
	}

	/**
	 * What one sees of it.
	 *
	 * @param landed   all of them are on the ground
	 * @param aboard   nobody is left down there, and the ship is gone
	 * @param ticking  the field is awake: somebody is not too far
	 * @param waits    the Aether is nobody's yet, in the whole world
	 * @param gone     ticks since anybody who may fight was there
	 * @param missing  ticks since he should be there and is not
	 */
	record Facts(Stage stage, int clock, boolean landed, boolean aboard, boolean ticking, boolean peaceful, boolean waits, int gone, int missing) {
	}

	/** Ticks with nobody there before he goes; without him before it is over. */
	static final int DESERTED = 300, MISSING = 100;
	/** Ticks the Aether takes to go back once he is dead: until then nobody has it from the altar. */
	static final int RETURNS = 60;
	/** Nothing lasts longer than that, a fight excepted. */
	static final int LONGEST = 900;

	private WatchRules() {
	}

	/**
	 * Whether he comes for somebody who may fight and walks up to the stone.
	 *
	 * @param waits  the Aether is nobody's yet
	 * @param lit    and it shows
	 * @param beaten he fell in this world already
	 * @param active he is there, or on his way
	 */
	static boolean comes(boolean waits, boolean lit, boolean beaten, boolean active, boolean peaceful) {
		return waits && lit && !beaten && !active && !peaceful;
	}

	/** Whether they are kept off the altar: from when his ship is in the sky until it is gone, or until the Aether is back when he is dead. */
	static boolean guards(Stage stage, int clock) {
		return stage != Stage.FALLEN || clock < RETURNS;
	}

	/** Whether it goes on after the world was closed. Whatever was in the air is no longer there: as if it had not begun, or as if it were over. */
	static boolean resumes(Stage stage) {
		return stage == Stage.FIGHT;
	}

	/**
	 * How far the help had come when the world is opened again. A ship that was on its way comes again from the start; once those it brings are out of it they are saved like
	 * the others, and nobody comes a second time.
	 *
	 * @param saved ticks since it was called, 0 before, -1 once it is over
	 * @param out   when they come out of it
	 */
	static int called(int saved, int out) {
		return saved >= out ? -1 : Math.min(saved, 1);
	}

	static Next next(Facts now) {
		if (now.peaceful) return Next.VANISH;
		if (now.stage == Stage.FIGHT) {
			if (now.missing >= MISSING) return Next.VANISH;
			// Taken all the same, by whoever builds: nothing is left to guard.
			if (now.gone >= DESERTED || !now.waits) return now.ticking ? Next.LEAVE : Next.VANISH;
			return Next.STAY;
		}
		if (!now.ticking || now.clock > LONGEST) return Next.VANISH;
		if (now.stage == Stage.COMES) return now.landed ? Next.FIGHT : Next.STAY;
		return now.aboard && now.clock > RETURNS ? Next.VANISH : Next.STAY;
	}
}
