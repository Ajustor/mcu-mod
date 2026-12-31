package com.mcumod.core.progression;

import com.mcumod.core.abilities.AbilityId;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Every skill node of every phase. Filled at mod init on both sides, read-only afterwards. */
public final class SkillTree {

	private static final Map<String, SkillNode> NODES = new LinkedHashMap<>();
	private static final Map<String, SkillNode> BY_ABILITY = new LinkedHashMap<>();
	/** Skills used by a gesture of their own, and what goes on a key in their place, if anything. */
	private static final Map<String, Optional<AbilityId>> GESTURES = new HashMap<>();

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
		branch(null, path, first, row, ability, training, last);
	}

	/** The same, that only exists for whoever has that serum. */
	public static void branch(Serum serum, String path, String first, int row, AbilityId ability, SkillNode training, String last) {
		register(new SkillNode(first, path, 0, row, 2, 8, 1, List.of(), null, SkillNode.Passive.SPECIAL, 1f).in(first).of(serum));
		register(SkillNode.ability(ability, path, 1, row, 3, 12, first).in(first).of(serum));
		register(training.in(first).of(serum));
		register(new SkillNode(last, path, 3, row, 4, 20, 1, List.of(training.id()), null, SkillNode.Passive.SPECIAL, 1f).in(first).of(serum));
	}

	/** What crowns a branch for whoever goes beyond level 30: one more ability, right of its last skill (level 30, 5 points). */
	public static void summit(AbilityId ability, String last) {
		SkillNode below = get(last);
		register(SkillNode.ability(ability, below.path(), below.column() + 1, below.row(), 5, 30, last).in(below.branch()).of(below.serum()));
	}

	/**
	 * This skill is used without a key (a weapon is thrown with a click), so it goes on none. What may go there is
	 * {@code instead}, which comes with it, or nothing when that is null.
	 */
	public static synchronized void gesture(AbilityId ability, AbilityId instead) {
		SkillNode node = forAbility(ability);
		if (node == null) throw new IllegalStateException("No skill for " + ability);
		GESTURES.put(node.id(), Optional.ofNullable(instead));
		if (instead != null) BY_ABILITY.put(instead.toString(), node);
	}

	/** What of that skill a player may put on a key, or null. */
	public static AbilityId onKey(SkillNode node) {
		Optional<AbilityId> instead = GESTURES.get(node.id());
		return instead == null ? node.ability() : instead.orElse(null);
	}

	public static SkillNode get(String id) {
		return NODES.get(id);
	}

	/** The node {@code ability} comes with, or null when the ability is not part of any tree. */
	public static SkillNode forAbility(AbilityId ability) {
		return BY_ABILITY.get(ability.toString());
	}

	public static Collection<SkillNode> all() {
		return Collections.unmodifiableCollection(NODES.values());
	}

	/** Whatever the serum: what is shown to a player, or counts for them, is {@link HeroProgress#tree}. */
	public static List<SkillNode> ofPath(String path) {
		return NODES.values().stream().filter(n -> n.path().equals(path)).toList();
	}
}
