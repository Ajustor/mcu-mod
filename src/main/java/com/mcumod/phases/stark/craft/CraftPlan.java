package com.mcumod.phases.stark.craft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * How to make so many of something out of what there is, over as many crafts as it takes. It knows nothing of tables, furnaces or presses: a
 * {@link Way} says what it takes and what comes out of it, and ways of all kinds follow each other. No Minecraft here.
 *
 * @param steps one after the other: what a step takes is there by the time it comes
 * @param taken what goes out of the stock for good
 * @param lacks what is missing; nothing is to be done then, and there are no steps
 */
public record CraftPlan<T, W>(List<Step<T, W>> steps, Map<T, Long> taken, Map<T, Long> lacks) {

	/** Crafts that may hang on each other. */
	static final int DEPTH = 12;
	/** Things looked at before it gives up: a game must not wait for it. */
	static final int PATIENCE = 20_000;

	/** So many of one of these, the first being the one liked best. */
	public record Need<T>(List<T> options, int count) {
	}

	/** @param how what the caller knows it by */
	public record Way<T, W>(W how, List<Need<T>> needs, T makes, int count) {
	}

	/** @param given what is used for each of its needs; times: how often it is done */
	public record Step<T, W>(Way<T, W> way, List<T> given, int times) {
	}

	public boolean isPossible() {
		return lacks.isEmpty();
	}

	/**
	 * @param ways   how a thing can be made, the best way first; empty for what cannot
	 * @param leaves what stays of one once it is used, a bucket of milk; null for nothing
	 */
	public static <T, W> CraftPlan<T, W> of(T wanted, int count, Map<T, Long> stock, Function<T, List<Way<T, W>>> ways, UnaryOperator<T> leaves) {
		return of(wanted, count, stock, ways, leaves, new int[]{PATIENCE});
	}

	/** @param patience what is left of it, for several searches in a row */
	private static <T, W> CraftPlan<T, W> of(T wanted, int count, Map<T, Long> stock, Function<T, List<Way<T, W>>> ways, UnaryOperator<T> leaves, int[] patience) {
		Search<T, W> search = new Search<>(stock, ways, leaves, patience);
		Lack<T> lack = search.make(wanted, count);
		if (lack != null) return new CraftPlan<>(List.of(), Map.of(), lack.what);
		Map<T, Long> taken = new LinkedHashMap<>();
		stock.forEach((thing, there) -> {
			long left = search.stock.get(thing);
			if (left < there && !thing.equals(wanted)) taken.put(thing, there - left);
		});
		return new CraftPlan<>(List.copyOf(search.steps), taken, Map.of());
	}

	/** How many of them could be made, up to that many; what it knows of when its patience runs out, which is one for all the counts it tries. */
	public static <T, W> int most(T wanted, int count, Map<T, Long> stock, Function<T, List<Way<T, W>>> ways, UnaryOperator<T> leaves) {
		int can = 0, cannot = count + 1;
		int[] patience = {PATIENCE};
		while (cannot - can > 1 && patience[0] > 0) {
			int middle = can + (cannot - can) / 2;
			if (of(wanted, middle, stock, ways, leaves, patience).isPossible()) can = middle;
			else cannot = middle;
		}
		return can;
	}

	/** @param some a part of it was there: it is worth telling what is missing for the rest */
	private record Lack<T>(Map<T, Long> what, boolean some) {
		long size() {
			return what.values().stream().mapToLong(Long::longValue).sum();
		}
	}

	private static final class Search<T, W> {

		final Map<T, Long> stock;
		final List<Step<T, W>> steps = new ArrayList<>();
		private final Function<T, List<Way<T, W>>> ways;
		private final UnaryOperator<T> leaves;
		/** What is being made already: an ingot out of a block out of ingots leads nowhere. */
		private final Set<T> making = new HashSet<>();
		/** What the stock was before each change, to go back. */
		private final List<Map.Entry<T, Long>> before = new ArrayList<>();
		private final int[] patience;

		Search(Map<T, Long> stock, Function<T, List<Way<T, W>>> ways, UnaryOperator<T> leaves, int[] patience) {
			this.patience = patience;
			this.stock = new HashMap<>(stock);
			this.ways = ways;
			this.leaves = leaves;
		}

		private long there(T thing) {
			return stock.getOrDefault(thing, 0L);
		}

		/** What may be used of it: none of what is being made. */
		private long free(T thing) {
			return making.contains(thing) ? 0 : there(thing);
		}

		private void add(T thing, long more) {
			before.add(Map.entry(thing, there(thing)));
			stock.merge(thing, more, Long::sum);
		}

		private void back(int mark, int step) {
			while (before.size() > mark) {
				Map.Entry<T, Long> last = before.removeLast();
				stock.put(last.getKey(), last.getValue());
			}
			while (steps.size() > step) steps.removeLast();
		}

		/** Puts so many more of it into the stock; otherwise nothing has changed, and it says what is missing. */
		Lack<T> make(T thing, long count) {
			Lack<T> itself = new Lack<>(Map.of(thing, count), false), best = null;
			if (making.size() >= DEPTH || --patience[0] < 0 || !making.add(thing)) return itself;
			boolean first = making.size() == 1;
			try {
				for (Way<T, W> way : ways.apply(thing)) {
					int mark = before.size(), step = steps.size();
					Lack<T> lack = follow(way, (count + way.count - 1) / way.count);
					if (lack == null) return null;
					back(mark, step);
					if (best == null || lack.some && !best.some || lack.some == best.some && lack.size() < best.size()) best = lack;
				}
			} finally {
				making.remove(thing);
			}
			// "Two ingots" says more than the ore nobody has, or eighteen nuggets.
			return best == null || !first && (!best.some || best.size() > count) ? itself : best;
		}

		private Lack<T> follow(Way<T, W> way, long times) {
			boolean some = false, whole = false;
			for (long left = times; left > 0; ) {
				int mark = before.size(), step = steps.size();
				long batch = left;
				// Some of one kind of planks, then of another.
				if (!whole) for (Need<T> need : way.needs) {
					long can = need.options.stream().mapToLong(this::free).max().orElse(0) / need.count;
					if (can > 0) batch = Math.min(batch, can);
				}
				List<T> given = new ArrayList<>();
				Map<T, Long> lacks = new LinkedHashMap<>();
				for (Need<T> need : way.needs) {
					some |= need.options.stream().anyMatch(one -> free(one) > 0);
					Lack<T> lack = obtain(need.options, need.count * batch, given);
					if (lack == null) continue;
					some |= lack.some;
					lack.what.forEach((what, much) -> lacks.merge(what, much, Long::sum));
				}
				if (!lacks.isEmpty()) {
					if (batch == left) return new Lack<>(lacks, some);
					back(mark, step);
					whole = true; // what is missing for all that is left, rather than for those few
					continue;
				}
				for (int i = 0; i < given.size(); i++) if (leaves.apply(given.get(i)) instanceof Object rest) {
					@SuppressWarnings("unchecked") T back = (T) rest;
					add(back, way.needs.get(i).count * batch);
				}
				steps.add(new Step<>(way, List.copyOf(given), Math.toIntExact(batch)));
				add(way.makes, way.count * batch);
				left -= batch;
			}
			return null;
		}

		/** Takes so many of one of these out of the stock, and makes what is not there. */
		private Lack<T> obtain(List<T> options, long count, List<T> given) {
			for (T one : options) if (free(one) >= count) {
				add(one, -count);
				given.add(one);
				return null;
			}
			Lack<T> best = null;
			for (T one : options.stream().sorted(Comparator.comparingLong((T thing) -> -free(thing))).toList()) {
				int mark = before.size(), step = steps.size();
				Lack<T> lack = make(one, count - free(one));
				// Making it may have used some of what was there.
				if (lack == null && free(one) < count) lack = new Lack<>(Map.of(one, count - free(one)), true);
				if (lack == null) {
					add(one, -count);
					given.add(one);
					return null;
				}
				back(mark, step);
				if (best == null || lack.some && !best.some || lack.some == best.some && lack.size() < best.size()) best = lack;
			}
			return best;
		}
	}
}
