package com.mcumod.core.abilities;

import java.util.Optional;

/**
 * Grants an ability for a slot given the caster's current state (worn suit, held item, unlocked relic...).
 * Each phase registers its own providers; {@link InputRouter} asks them in priority order.
 */
@FunctionalInterface
public interface AbilityProvider {

	record Grant(AbilityId ability, AbilitySource source, int tier) {
	}

	Optional<Grant> provide(AbilityCaster caster, ActionSlot slot);
}
