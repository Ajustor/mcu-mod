package com.mcumod.core.matter;

/**
 * Some matter that lives on a body and goes where it is wanted: when there is not enough to cover all of it, the parts that serve are
 * covered first and the others are left with holes. It knows neither what it is made of nor what the parts are, only their sizes, what
 * each keeps whatever happens, how much each is wanted and how many ticks it takes to flow from one to another. Whoever tells it the
 * same things gets the same body: the server and every client run their own. No Minecraft types, unit-tested.
 */
public final class MovingMatter {

	/** What is covered may change by that much without anything flowing: a scratch, a mend. */
	private static final float SMALL = 0.05f;
	/** Ticks its surface goes on stirring once it has stopped, less and less. */
	public static final int SETTLES = 6;

	private final float[] sizes, least;
	private final int ticks;
	private final float[] before, now;
	private final float[] stirred, stirs;
	private float[] target;
	private float[] wants;
	private int there, left;
	private boolean flows;

	/**
	 * @param sizes of the parts, in any unit
	 * @param least share of each that stays covered as long as there is that much matter
	 * @param ticks it takes to flow from where it is to where it is wanted
	 */
	public MovingMatter(float[] sizes, float[] least, int ticks) {
		this.sizes = sizes.clone();
		this.least = least.clone();
		this.ticks = ticks;
		before = new float[sizes.length];
		now = new float[sizes.length];
		stirred = new float[sizes.length];
		stirs = new float[sizes.length];
	}

	/**
	 * One tick. The first one finds it where it is wanted: nothing flows on somebody who only comes into sight.
	 *
	 * @param matter share of all the parts that are there that it can cover, 1 for all of it
	 * @param wanted how much more each part is wanted than the others, see {@link #share}
	 * @param there  the parts there are, a bit each: the others hold nothing
	 */
	public void tick(float matter, float[] wanted, int there) {
		float[] to = share(sizes, least, matter, wanted, there);
		boolean first = target == null;
		if (first || there != this.there || !java.util.Arrays.equals(wants, wanted) || far(to, target)) left = first ? 0 : ticks;
		target = to;
		wants = wanted.clone();
		this.there = there;
		System.arraycopy(now, 0, before, 0, now.length);
		// The same share of the way for all of them: whatever leaves a part is on its way to another, and none is lost.
		for (int i = 0; i < now.length; i++) now[i] = left <= 1 ? to[i] : now[i] + (to[i] - now[i]) / left;
		if (first) System.arraycopy(now, 0, before, 0, now.length);
		System.arraycopy(stirs, 0, stirred, 0, stirs.length);
		for (int i = 0; i < stirs.length; i++) stirs[i] = left > 0 && Math.abs(now[i] - before[i]) > 1e-3f ? 1f : Math.max(0f, stirs[i] - 1f / SETTLES);
		flows = left > 0;
		left = Math.max(0, left - 1);
	}

	private static boolean far(float[] to, float[] from) {
		for (int i = 0; i < to.length; i++) if (Math.abs(to[i] - from[i]) > SMALL) return true;
		return false;
	}

	/** How much of that part is covered, exactly 1 when all of it is. @param partial between the last two ticks */
	public float cover(int part, float partial) {
		return before[part] + (now[part] - before[part]) * partial;
	}

	/** Whether some of it is on its way to that part. */
	public boolean gathers(int part) {
		return flows && now[part] - before[part] > 0.01f;
	}

	/** How much the surface of that part stirs: 1 while some comes or goes, then less and less, and exactly 0 at rest. */
	public float stirs(int part, float partial) {
		return stirred[part] + (stirs[part] - stirred[part]) * partial;
	}

	/** Something else moves it, that knows nothing of how much there is. */
	public void stir(int part) {
		stirs[part] = 1f;
	}

	/**
	 * Where that much matter goes. Each part gets as much of its own size as it is wanted, but no more than all of it: what is too much
	 * for one goes to the others.
	 *
	 * @param wanted 1 for a part like any other, 8 for one that is wanted eight times more
	 * @return how much of each part is covered; for one that is not there, what it would be
	 */
	public static float[] share(float[] sizes, float[] least, float matter, float[] wanted, int there) {
		float[] cover = new float[sizes.length];
		double all = 0, kept = 0;
		for (int i = 0; i < sizes.length; i++) {
			if ((there >> i & 1) == 0) continue;
			all += sizes[i];
			kept += sizes[i] * least[i];
		}
		if (matter >= 1f || all <= 0) {
			java.util.Arrays.fill(cover, matter >= 1f ? 1f : Math.max(0f, matter));
			return cover;
		}
		double budget = Math.max(0f, matter) * all;
		if (budget <= kept) { // not even that: they give up the same share of it
			for (int i = 0; i < cover.length; i++) cover[i] = (float) (least[i] * budget / kept);
			return cover;
		}
		double low = 0, high = 0;
		for (float want : wanted) high = Math.max(high, 1 / Math.max(1e-3, want));
		for (int step = 0; step < 48; step++) {
			double level = (low + high) / 2, used = 0;
			for (int i = 0; i < sizes.length; i++) if ((there >> i & 1) != 0) used += sizes[i] * at(level, wanted[i], least[i]);
			if (used < budget) low = level;
			else high = level;
		}
		for (int i = 0; i < cover.length; i++) cover[i] = (float) at(low, wanted[i], least[i]);
		return cover;
	}

	private static double at(double level, float want, float least) {
		return Math.clamp(level * want, least, 1);
	}
}
