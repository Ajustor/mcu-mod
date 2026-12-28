package com.mcumod.core.suit;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Which suit does what is asked, when none is named. No Minecraft here. */
public final class SuitChoice {

	/** Blocks more than the nearest one that still count as near: among those the charge decides. */
	public static final double NEAR = 32;

	/** @param charge what is left in it */
	public record Candidate<T>(T suit, double blocks, long charge) {
	}

	private SuitChoice() {
	}

	/** The one with the most charge among the nearest; the nearer one when two have as much. */
	public static <T> Optional<T> best(List<Candidate<T>> all) {
		double nearest = all.stream().mapToDouble(Candidate::blocks).min().orElse(0);
		return all.stream().filter(c -> c.blocks <= nearest + NEAR).max(Comparator.comparingLong((Candidate<T> c) -> c.charge).thenComparing(Comparator.comparingDouble((Candidate<T> c) -> c.blocks).reversed())).map(Candidate::suit);
	}

	/** Those with the most charge, the nearer one first when two have as much. */
	public static <T> List<T> strongest(List<Candidate<T>> all, int most) {
		return all.stream().sorted(Comparator.comparingLong((Candidate<T> c) -> -c.charge).thenComparingDouble(Candidate::blocks)).limit(Math.max(0, most)).map(Candidate::suit).toList();
	}

	/** Of those that are busy with an order, given at these times: how many of the oldest have to stop for a new one. */
	public static int tooMany(int busy, int limit) {
		return Math.max(0, busy + 1 - limit);
	}
}
