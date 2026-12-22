package com.mcumod.core.abilities;

/**
 * Declarative cost of one cast.
 *
 * @param resource      gauge consumed (may be null for free abilities)
 * @param amount        amount consumed on success
 * @param heat          OVERHEAT added on success
 * @param cooldownTicks cooldown started on success
 */
public record AbilityCost(ResourceType resource, float amount, float heat, int cooldownTicks) {
	public static final AbilityCost FREE = new AbilityCost(null, 0f, 0f, 0);

	/** Nothing but a cooldown. */
	public static AbilityCost free(int cooldownTicks) {
		return new AbilityCost(null, 0f, 0f, cooldownTicks);
	}
}
