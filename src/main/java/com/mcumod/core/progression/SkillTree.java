package com.mcumod.core.progression;

import com.mcumod.core.abilities.AbilityId;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every skill node of every phase. Filled at mod init on both sides, read-only afterwards. */
public final class SkillTree {

	private static final Map<String, SkillNode> NODES = new LinkedHashMap<>();
	private static final Map<String, SkillNode> BY_ABILITY = new LinkedHashMap<>();

	private SkillTree() {
	}

	/** Parents must be registered before their children. */
	public static synchronized void register(SkillNode node) {
		for (String parent : node.requires()) {
			if (!NODES.containsKey(parent)) throw new IllegalStateException(node.id() + " requires unknown skill " + parent);
		}
		if (NODES.putIfAbsent(node.id(), node) != null) throw new IllegalStateException("Duplicate skill " + node.id());
		if (node.ability() != null) BY_ABILITY.put(node.ability().toString(), node);
	}

	/**
	 * One of the two ways a tree parts in, on a row of its own: what changes the hero (level 8, 2 points), a new ability (12, 3),
	 * a passive, and what crowns it all (20, 4). The branch has the name of its first skill.
	 */
	public static void branch(String path, String first, int row, AbilityId ability, SkillNode training, String last) {
		register(new SkillNode(first, path, 0, row, 2, 8, 1, List.of(), null, SkillNode.Passive.SPECIAL, 1f).in(first));
		register(SkillNode.ability(ability, path, 1, row, 3, 12, first).in(first));
		register(training.in(first));
		register(new SkillNode(last, path, 3, row, 4, 20, 1, List.of(training.id()), null, SkillNode.Passive.SPECIAL, 1f).in(first));
	}

	/** What crowns a branch for whoever goes beyond level 30: one more ability, right of its last skill (level 30, 5 points). */
	public static void summit(AbilityId ability, String last) {
		SkillNode below = get(last);
		register(SkillNode.ability(ability, below.path(), below.column() + 1, below.row(), 5, 30, last).in(below.branch()));
	}

	public static SkillNode get(String id) {
		return NODES.get(id);
	}

	/** The node unlocking {@code ability}, or null when the ability is not part of any tree. */
	public static SkillNode forAbility(AbilityId ability) {
		return BY_ABILITY.get(ability.toString());
	}

	public static Collection<SkillNode> all() {
		return Collections.unmodifiableCollection(NODES.values());
	}

	public static List<SkillNode> ofPath(String path) {
		return NODES.values().stream().filter(n -> n.path().equals(path)).toList();
	}
}
