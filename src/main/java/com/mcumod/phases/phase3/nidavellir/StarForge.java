package com.mcumod.phases.phase3.nidavellir;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * What can be made in the light of a star. Written without the game's classes, so that the rules can be tested alone;
 * {@code T} is an item.
 */
public final class StarForge<T> {

	/** @param cost what goes into the crucible, and how many of each */
	public record Work<T>(String name, Map<T, Integer> cost, Supplier<T> result) {
	}

	private final List<Work<T>> works = new ArrayList<>();

	public Work<T> add(String name, Map<T, Integer> cost, Supplier<T> result) {
		Work<T> work = new Work<>(name, new LinkedHashMap<>(cost), result);
		works.add(work);
		return work;
	}

	public List<Work<T>> all() {
		return List.copyOf(works);
	}

	/** Those that can still be made with what is in there. */
	public List<Work<T>> possible(Map<T, Integer> contents) {
		return works.stream().filter(work -> contents.entrySet().stream().allMatch(in -> work.cost().getOrDefault(in.getKey(), 0) >= in.getValue())).toList();
	}

	/** Whether one more of that leads somewhere. */
	public boolean accepts(Map<T, Integer> contents, T more) {
		Map<T, Integer> after = new LinkedHashMap<>(contents);
		after.merge(more, 1, Integer::sum);
		return !possible(after).isEmpty();
	}

	/** What the crucible holds exactly the metal of, or null. */
	public Work<T> ready(Map<T, Integer> contents) {
		return works.stream().filter(work -> work.cost().equals(contents)).findFirst().orElse(null);
	}
}
