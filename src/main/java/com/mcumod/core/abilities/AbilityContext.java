package com.mcumod.core.abilities;

/**
 * Everything an ability needs to run once.
 *
 * @param caster who casts
 * @param slot   slot that triggered it
 * @param source what granted it (suit, item, relic, innate, spell)
 * @param tier   power tier (1 = base), lets later phases scale the same ability
 */
public record AbilityContext(AbilityCaster caster, ActionSlot slot, AbilitySource source, int tier) {
}
