package com.mcumod.core.abilities;

/**
 * One castable ability. Implementations contain ONLY the gameplay effect ({@link #execute}); costs, cooldowns,
 * heat and client events are applied uniformly by {@link CastPipeline}. Items and armour never hard-code effects:
 * they merely make abilities available through an {@link AbilityProvider}.
 */
public interface Ability {

	AbilityId id();

	AbilityCost cost();

	/** Hero path this ability belongs to (experience, passives), or null. */
	default String path() {
		return null;
	}

	/** Step 1: equipment / worthiness / state checks. Must not mutate anything. */
	default boolean checkPrerequisites(AbilityContext ctx) {
		return true;
	}

	/**
	 * Between steps 1 and 2: this press ends something the caster started earlier (closes their portal...). Return
	 * {@code true} if it did: the press is then over, free and without cooldown.
	 */
	default boolean endPrevious(AbilityContext ctx) {
		return false;
	}

	/**
	 * Step 3: server-side effect. Return {@code false} if nothing happened (e.g. no valid target and the ability
	 * should not consume its cost). Runs after resource/cooldown checks, before they are committed.
	 */
	boolean execute(AbilityContext ctx);
}
