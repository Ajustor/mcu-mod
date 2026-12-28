package com.mcumod.phases.stark.power;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cables that touch each other, and the machines around them.
 *
 * @param machines each with the cables it is reached from
 */
public record CableGraph<P>(Set<P> cables, Map<P, List<P>> machines) {

	/** Where the cables are. */
	public interface Place<P> {

		Iterable<P> around(P place);

		boolean isCable(P place);

		/** Whether it takes or gives current on the side of that cable. */
		boolean isMachine(P place, P cable);
	}

	/** Everything reached from that cable without going through a machine. */
	public static <P> CableGraph<P> from(P cable, Place<P> place) {
		CableGraph<P> graph = new CableGraph<>(new LinkedHashSet<>(), new LinkedHashMap<>());
		ArrayDeque<P> next = new ArrayDeque<>();
		graph.cables.add(cable);
		next.add(cable);
		while (!next.isEmpty()) {
			P here = next.poll();
			for (P there : place.around(here)) {
				if (graph.cables.contains(there)) continue;
				if (place.isCable(there)) {
					graph.cables.add(there);
					next.add(there);
				} else if (place.isMachine(there, here)) graph.machines.computeIfAbsent(there, p -> new ArrayList<>()).add(here);
			}
		}
		return graph;
	}
}
