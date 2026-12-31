package com.mcumod.phases.octopus;

import java.util.Arrays;

/**
 * Which arm does what: the one place that decides it. An arm does one thing at a time, and what asks for one gets it, or not. What their wearer
 * orders goes before what the arms do by instinct, and that before their chores: an order takes an arm away from either, never from another
 * order. While they carry their wearer two of them do nothing else. No Minecraft types, unit-tested.
 */
public final class ArmTasks {

	/** What an arm may be busy with; none of it takes an arm from what matters as much. */
	public enum Job {
		/** Holds somebody, or something on its way here. */
		GRAB(2),
		/** One of the two crossed in front. */
		GUARD(2),
		/** Strikes what its wearer looks at. */
		STRIKE(2),
		/** Fights on its own. */
		FIGHT(1),
		/** Stops one blow. */
		PARRY(1),
		/** Digs with its wearer. */
		DIG(1),
		/** Brings back what fell. */
		FETCH(0),
		/** Mends somebody. */
		MEND(0);

		private final int rank;

		Job(int rank) {
			this.rank = rank;
		}
	}

	/** For an arm that is busy until it is told otherwise. */
	public static final long ALWAYS = Long.MAX_VALUE;
	/** Those that do not leave their wearer on the ground while they carry. */
	public static final int STAY = 2;
	/** No arm. */
	public static final int NONE = -1;

	private final Job[] jobs = new Job[ArmChain.ARMS];
	private final long[] until = new long[ArmChain.ARMS], rests = new long[ArmChain.ARMS];
	private boolean carries, stowed;
	private int last = ArmChain.ARMS - 1;

	/** What that arm is busy with, or null. */
	public Job job(int arm) {
		return jobs[arm];
	}

	public boolean isIdle(int arm) {
		return jobs[arm] == null;
	}

	/** How many are busy with that. */
	public int count(Job job) {
		int n = 0;
		for (Job one : jobs) if (one == job) n++;
		return n;
	}

	/** How many are busy with anything. */
	public int busy() {
		return ArmChain.ARMS - count(null);
	}

	/** The first one busy with that, or {@link #NONE}. */
	public int first(Job job) {
		for (int i = 0; i < jobs.length; i++) if (jobs[i] == job) return i;
		return NONE;
	}

	/** They hold their wearer in the air, or no longer. What is then too much has to be let go of: see {@link #tooMany}. */
	public void carry(boolean on) {
		carries = on;
	}

	/** In the harness, or not all out of it yet: none of them does anything, by instinct or by order. */
	public void stow(boolean on) {
		stowed = on;
	}

	/** An arm to call back for two of them to hold their wearer, the least useful first, or {@link #NONE}. */
	public int tooMany() {
		if (!carries || busy() <= ArmChain.ARMS - STAY) return NONE;
		int worst = NONE;
		for (int i = 0; i < jobs.length; i++) if (jobs[i] != null && (worst == NONE || jobs[i].rank < jobs[worst].rank)) worst = i;
		return worst;
	}

	/** How many could be given that now, those that already do it included. */
	public int available(Job job, long now) {
		if (stowed) return 0;
		int n = count(job), spare = room();
		for (int i = 0; i < jobs.length; i++) {
			if (jobs[i] == null) {
				if (spare > 0 && !rests(i, job, now)) {
					n++;
					spare--;
				}
			} else if (jobs[i] != job && jobs[i].rank < job.rank) n++;
		}
		return n;
	}

	/**
	 * Gives an arm that job: one that does nothing, or else one that does something less important.
	 *
	 * @param until when it is over by itself, or {@link #ALWAYS}
	 * @param order arms from the one that suits best to the one that suits least; those that are not in it are not asked
	 * @return the arm, or {@link #NONE} when all of them have better to do
	 */
	public int take(Job job, long now, long until, int... order) {
		if (stowed) return NONE;
		int arm = NONE;
		if (room() > 0) for (int i : order) {
			if (jobs[i] != null || rests(i, job, now)) continue;
			arm = i;
			break;
		}
		if (arm == NONE) for (int i : order) {
			if (jobs[i] != null && jobs[i].rank < job.rank && (arm == NONE || jobs[i].rank < jobs[arm].rank)) arm = i;
		}
		if (arm == NONE) return NONE;
		jobs[arm] = job;
		this.until[arm] = until;
		if (job == Job.STRIKE || job == Job.FIGHT) last = arm;
		return arm;
	}

	/** As many as asked, or none at all. */
	public int[] takeAll(Job job, int many, long now, long until, int... order) {
		if (available(job, now) - count(job) < many) return new int[0];
		int[] arms = new int[many];
		for (int i = 0; i < many; i++) {
			arms[i] = take(job, now, until, order);
			if (arms[i] != NONE) continue;
			for (int k = 0; k < i; k++) drop(arms[k]);
			return new int[0];
		}
		return arms;
	}

	/** It goes on with what it does. */
	public void extend(int arm, long until) {
		if (jobs[arm] != null) this.until[arm] = until;
	}

	public void drop(int arm) {
		jobs[arm] = null;
	}

	/** Done with that, and it stops no blow before then. */
	public void rest(int arm, long until) {
		rests[arm] = until;
	}

	/** Nothing goes on, and all of them are rested. Where they are does not change. */
	public void clear() {
		Arrays.fill(jobs, null);
		Arrays.fill(rests, 0);
		carries = false;
	}

	/** Arms whose time is over: they do nothing from now on. One bit each. */
	public int over(long now) {
		int over = 0;
		for (int i = 0; i < jobs.length; i++) {
			if (jobs[i] == null || now < until[i]) continue;
			jobs[i] = null;
			over |= 1 << i;
		}
		return over;
	}

	/** Each in its turn: the one after the last that struck comes first, right then left. */
	public int[] inTurn() {
		int[] order = new int[ArmChain.ARMS];
		for (int i = 0; i < order.length; i++) order[i] = turn(turnOf(last) + 1 + i);
		return order;
	}

	/** The two of the shoulders, then those of the hips; those of that side first. */
	public static int[] fromAbove(int side) {
		int right = side < 0 ? 0 : 2, left = 2 - right;
		return new int[]{right, left, right + 1, left + 1};
	}

	/** Both of that side, then the others. @param high begin with the shoulder */
	public static int[] fromThe(int side, boolean high) {
		int near = side < 0 ? 0 : 2, far = 2 - near, a = high ? 0 : 1;
		return new int[]{near + a, near + 1 - a, far + a, far + 1 - a};
	}

	/** Right shoulder, left hip, left shoulder, right hip. */
	private static final int[] TURNS = {0, 3, 2, 1};

	private static int turn(int i) {
		return TURNS[Math.floorMod(i, TURNS.length)];
	}

	private static int turnOf(int arm) {
		for (int i = 0; i < TURNS.length; i++) if (TURNS[i] == arm) return i;
		return 0;
	}

	/** How many idle ones may still leave. */
	private int room() {
		return carries ? ArmChain.ARMS - STAY - busy() : ArmChain.ARMS;
	}

	private boolean rests(int arm, Job job, long now) {
		return job == Job.PARRY && now < rests[arm];
	}
}
