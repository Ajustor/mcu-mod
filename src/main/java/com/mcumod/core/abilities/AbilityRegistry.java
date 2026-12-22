package com.mcumod.core.abilities;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** All abilities known to this build. Abilities are code, not data, so a plain map is enough. */
public final class AbilityRegistry {

	private final Map<AbilityId, Ability> abilities = new LinkedHashMap<>();

	public <A extends Ability> A register(A ability) {
		if (abilities.putIfAbsent(ability.id(), ability) != null) {
			throw new IllegalStateException("Duplicate ability " + ability.id());
		}
		return ability;
	}

	public Optional<Ability> get(AbilityId id) {
		return Optional.ofNullable(abilities.get(id));
	}

	public Collection<Ability> all() {
		return Collections.unmodifiableCollection(abilities.values());
	}
}
