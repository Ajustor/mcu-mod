package com.mcumod.core.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** Who takes on whom when several suits fight together. No world here, unit-tested. */
public final class SuitTargets {

	/** @param now whom it is after already, or null */
	public record Fighter<S, F>(S suit, Vec3 at, F now) {
	}

	/**
	 * @param threat it is after somebody they protect: before all others
	 * @param most   how many suits may be on it
	 */
	public record Foe<F>(F foe, Vec3 at, boolean threat, int most) {
	}

	private SuitTargets() {
	}

	/**
	 * One each as long as there are enough of them, those that threaten somebody first, then the nearest to that place; a suit stays on the one it
	 * has if it can. Once each has one, the suits that are left help the others, spread evenly.
	 *
	 * @return whom each suit takes; a suit that has nobody is not in it
	 */
	public static <S, F> Map<S, F> share(List<Fighter<S, F>> suits, List<Foe<F>> foes, Vec3 around) {
		Map<S, F> shared = new LinkedHashMap<>();
		Map<F, Integer> load = new HashMap<>();
		List<Fighter<S, F>> free = new ArrayList<>(suits);
		List<Foe<F>> first = foes.stream().filter(f -> f.most > 0)
				.sorted(Comparator.comparing((Foe<F> f) -> !f.threat).thenComparing(f -> suits.stream().noneMatch(s -> f.foe.equals(s.now))).thenComparingDouble(f -> f.at.distanceToSqr(around)))
				.limit(suits.size()).toList();
		for (Foe<F> foe : first) free.stream().filter(s -> foe.foe.equals(s.now)).findFirst().ifPresent(s -> take(s, foe, free, shared, load));
		for (Foe<F> foe : first) if (!load.containsKey(foe.foe)) nearest(free, foe).ifPresent(s -> take(s, foe, free, shared, load));
		for (Fighter<S, F> suit : List.copyOf(free)) {
			first.stream().filter(f -> load.getOrDefault(f.foe, 0) < f.most)
					.min(Comparator.comparingInt((Foe<F> f) -> load.getOrDefault(f.foe, 0)).thenComparing(f -> !f.foe.equals(suit.now)).thenComparingDouble(f -> f.at.distanceToSqr(suit.at)))
					.ifPresent(f -> take(suit, f, free, shared, load));
		}
		return shared;
	}

	private static <S, F> Optional<Fighter<S, F>> nearest(List<Fighter<S, F>> free, Foe<F> foe) {
		return free.stream().min(Comparator.comparingDouble(s -> s.at.distanceToSqr(foe.at)));
	}

	private static <S, F> void take(Fighter<S, F> suit, Foe<F> foe, List<Fighter<S, F>> free, Map<S, F> shared, Map<F, Integer> load) {
		free.remove(suit);
		shared.put(suit.suit, foe.foe);
		load.merge(foe.foe, 1, Integer::sum);
	}

	/**
	 * Which way each of several who go along with somebody keeps to: evenly all around, without passing one another.
	 *
	 * @param angles where each is now, seen from there, in degrees
	 * @return the same for where they should be
	 */
	public static double side(List<Double> angles, int which) {
		double mine = Math.floorMod(Math.round(angles.get(which) * 1000), 360_000L);
		int before = 0;
		for (int i = 0; i < angles.size(); i++) {
			double other = Math.floorMod(Math.round(angles.get(i) * 1000), 360_000L);
			if (other < mine || other == mine && i < which) before++;
		}
		return (before + 0.5) * 360 / angles.size();
	}
}
