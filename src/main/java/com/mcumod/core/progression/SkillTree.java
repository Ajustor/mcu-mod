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
