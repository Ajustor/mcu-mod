package com.mcumod.phases.stark.station;

import com.mcumod.core.suit.SuitPart;
import com.mcumod.phases.stark.StarkPower;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Where the missing parts of a suit that comes apart are asked for. Each comes from the nearest station that has it, and one charge pays
 * for them all: the nearest first, for as long as it lasts. No world here, unit-tested.
 *
 * @param orders the stations that send something
 * @param lacking what the first station that sends nothing would take, or 0 if they all do
 */
record PartsPlan<T>(List<Order<T>> orders, long lacking) {

	/** A station and what it holds. */
	record Source<T>(T place, Set<SuitPart> parts, double blocks) {
	}

	record Order<T>(T place, Set<SuitPart> parts, long cost) {
	}

	static <T> PartsPlan<T> of(Set<SuitPart> missing, List<Source<T>> sources, long charge) {
		Set<SuitPart> left = EnumSet.noneOf(SuitPart.class);
		left.addAll(missing);
		List<Order<T>> orders = new ArrayList<>();
		long lacking = 0;
		for (Source<T> source : sources.stream().sorted(Comparator.comparingDouble(Source::blocks)).toList()) {
			Set<SuitPart> parts = EnumSet.noneOf(SuitPart.class);
			parts.addAll(source.parts);
			parts.retainAll(left);
			if (parts.isEmpty()) continue;
			long cost = StarkPower.call(source.blocks, parts.size());
			left.removeAll(parts); // one further away would cost more
			if (cost > charge) {
				if (lacking == 0) lacking = cost;
				continue;
			}
			charge -= cost;
			orders.add(new Order<>(source.place, parts, cost));
		}
		return new PartsPlan<>(orders, lacking);
	}
}
