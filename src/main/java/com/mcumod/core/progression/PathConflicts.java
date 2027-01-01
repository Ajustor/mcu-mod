package com.mcumod.core.progression;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Powers that cannot share a body. Gamma leaves room for nothing else; the heir of Thor has no reactor in the chest; a spider's
 * bite and the heart-shaped herb exclude each other. What is learnt or worn (mystic arts, agent, Ant-Man) goes with everything.
 */
public final class PathConflicts {

	/** Each pair once. */
	private static final Map<String, Set<String>> EXCLUDED = Map.of(
			"loki", Set.of("hulk"),
			"hulk", Set.of("iron_man", "soldier", "thor", "spider", "panther", "falcon", "chaos", "cosmic"),
			"thor", Set.of("iron_man"),
			"octopus", Set.of("hulk", "spider"),
			"spider", Set.of("panther"));

	private PathConflicts() {
	}

	public static boolean exclude(String one, String other) {
		return EXCLUDED.getOrDefault(one, Set.of()).contains(other) || EXCLUDED.getOrDefault(other, Set.of()).contains(one);
	}

	/** Those among {@code owned} that keep {@code wanted} out, in a stable order. */
	public static List<String> between(Collection<String> owned, String wanted) {
		return owned.stream().filter(path -> exclude(path, wanted)).sorted().toList();
	}
}
