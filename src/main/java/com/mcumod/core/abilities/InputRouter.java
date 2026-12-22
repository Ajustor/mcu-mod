package com.mcumod.core.abilities;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Resolves "player pressed slot X" into a concrete ability, independently of the held item.
 * Higher priority providers win (e.g. a Phase 3 nanotech suit overriding a Phase 1 Mark suit).
 */
public final class InputRouter {

	private record Entry(int priority, AbilityProvider provider) {
	}

	private final List<Entry> providers = new ArrayList<>();

	public void register(int priority, AbilityProvider provider) {
		providers.add(new Entry(priority, provider));
		providers.sort(Comparator.comparingInt(Entry::priority).reversed());
	}

	public Optional<AbilityProvider.Grant> resolve(AbilityCaster caster, ActionSlot slot) {
		for (Entry e : providers) {
			Optional<AbilityProvider.Grant> grant = e.provider().provide(caster, slot);
			if (grant.isPresent()) return grant;
		}
		return Optional.empty();
	}
}
