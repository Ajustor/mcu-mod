package com.mcumod.core.progression;

import com.mcumod.core.abilities.AbilityId;
import java.util.List;

/**
 * One node of a skill tree: either unlocks an ability, or is a passive bonus with several ranks.
 *
 * @param id            stable save id, also the lang key {@code skill.mcu.<id>}
 * @param path          owning {@link HeroPath} id
 * @param column        place on the map of the skill screen: any whole number, negative to the left of the others
 * @param row           place on that map, negative above the others
 * @param cost          points per rank; 0 = known from the start by whoever has the path (or the item)
 * @param requiredLevel path level needed for the first rank (each further rank asks for one more level)
 * @param maxRank       1 for abilities
 * @param requires      ids of nodes that must have at least one rank
 * @param ability       unlocked ability, or null for a passive
 * @param passive       kind of bonus, or null for an ability
 * @param perRank       bonus per rank (0.1 = 10 %); meaning depends on {@code passive}
 * @param knowledge     what has to be learnt in the world to have this skill (a book read...), or null: see {@link #taught}
 * @param branch        one of the two ways the tree of a hero parts in, or null for its trunk: see {@link #in}
 * @param serum         the serum one needs for this skill to exist at all, or null for everybody: see {@link #of}
 */
public record SkillNode(String id, String path, int column, int row, int cost, int requiredLevel, int maxRank,
		List<String> requires, AbilityId ability, Passive passive, float perRank, String knowledge, String branch, Serum serum) {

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
		if (knowledge != null && cost != 0) throw new IllegalArgumentException(id + ": taught, so it costs no point");
	}

	public SkillNode(String id, String path, int column, int row, int cost, int requiredLevel, int maxRank,
			List<String> requires, AbilityId ability, Passive passive, float perRank) {
		this(id, path, column, row, cost, requiredLevel, maxRank, requires, ability, passive, perRank, null, null, null);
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

	/**
	 * The same skill, had by learning {@code knowledge} ({@link HeroPowers#teach}) instead of spending points: it comes by itself
	 * at its level, then one rank per level. {@code requires} only says where it hangs on the map. The lang key
	 * {@code knowledge.mcu.<knowledge>} tells whoever does not know yet where to look.
	 */
	public SkillNode taught(String knowledge) {
		return new SkillNode(id, path, column, row, 0, requiredLevel, maxRank, requires, ability, passive, perRank, knowledge, branch, serum);
	}

	/** The same skill, on that branch: whoever has a skill of one branch of a path cannot learn any of another. */
	public SkillNode in(String branch) {
		return new SkillNode(id, path, column, row, cost, requiredLevel, maxRank, requires, ability, passive, perRank, knowledge, branch, serum);
	}

	/** The same skill, for whoever has that serum: to the others it is not there, not even locked. */
	public SkillNode of(Serum serum) {
		return new SkillNode(id, path, column, row, cost, requiredLevel, maxRank, requires, ability, passive, perRank, knowledge, branch, serum);
	}

	public boolean isFor(Serum serum) {
		return this.serum == null || this.serum == serum;
	}

	public boolean isTaught() {
		return knowledge != null;
	}

	/** Had from the start by whoever has the path, or the object. */
	public boolean isInnate() {
		return cost == 0 && knowledge == null;
	}
}
