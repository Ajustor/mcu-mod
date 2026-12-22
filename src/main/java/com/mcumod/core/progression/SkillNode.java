package com.mcumod.core.progression;

import com.mcumod.core.abilities.AbilityId;
import java.util.List;

/**
 * One node of a skill tree: either unlocks an ability, or is a passive bonus with several ranks.
 *
 * @param id            stable save id, also the lang key {@code skill.mcu.<id>}
 * @param path          owning {@link HeroPath} id
 * @param column        grid position in the skill screen
 * @param row           grid position in the skill screen
 * @param cost          points per rank; 0 = known from the start by whoever has the path (or the item)
 * @param requiredLevel path level needed for the first rank (each further rank asks for one more level)
 * @param maxRank       1 for abilities
 * @param requires      ids of nodes that must have at least one rank
 * @param ability       unlocked ability, or null for a passive
 * @param passive       kind of bonus, or null for an ability
 * @param perRank       bonus per rank (0.1 = 10 %); meaning depends on {@code passive}
 */
public record SkillNode(String id, String path, int column, int row, int cost, int requiredLevel, int maxRank,
		List<String> requires, AbilityId ability, Passive passive, float perRank) {

	public enum Passive {
		/** Path abilities hit harder. */
		DAMAGE,
		/** Path abilities cost less of their resource. */
		COST,
		/** Path abilities build less heat. */
		HEAT,
		/** Path cooldowns are shorter. */
		COOLDOWN,
		/** Read by one specific feature through {@code HeroPowers.rank(player, id)}. */
		SPECIAL
	}

	public SkillNode {
		requires = List.copyOf(requires);
		if ((ability == null) == (passive == null)) throw new IllegalArgumentException(id + ": ability XOR passive");
	}

	/** The node id of an ability is its id path ({@code mcu:unibeam} → {@code unibeam}). */
	public static SkillNode ability(AbilityId ability, String path, int column, int row, int cost, int level, String... requires) {
		String full = ability.toString();
		return new SkillNode(full.substring(full.indexOf(':') + 1), path, column, row, cost, level, 1,
				List.of(requires), ability, null, 0f);
	}

	public static SkillNode passive(String id, String path, int column, int row, int level, int maxRank, Passive kind,
			float perRank, String... requires) {
		return new SkillNode(id, path, column, row, 1, level, maxRank, List.of(requires), null, kind, perRank);
	}

	/** Known without spending points. */
	public boolean isInnate() {
		return cost == 0;
	}
}
