package com.mcumod.core.abilities;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Resolves "player pressed slot X" into a concrete ability. Worn and held equipment offers one ability per key
 * ({@link #equipment}, higher priority providers win); what the player put on a key goes first, as long as it can work
 * right now. An ability moved to another key leaves its own, which takes over what it replaced: keys are exchanged,
 * nothing is doubled and nothing silently disappears.
 */
public final class InputRouter {

	private record Entry(int priority, AbilityProvider provider) {
	}

	private final AbilityRegistry registry;
	private final List<Entry> providers = new ArrayList<>();

	public InputRouter(AbilityRegistry registry) {
		this.registry = registry;
	}

	public void register(int priority, AbilityProvider provider) {
		providers.add(new Entry(priority, provider));
		providers.sort(Comparator.comparingInt(Entry::priority).reversed());
	}

	/** What the equipment alone puts on this key. */
	public Optional<AbilityProvider.Grant> equipment(AbilityCaster caster, ActionSlot slot) {
		for (Entry e : providers) {
			Optional<AbilityProvider.Grant> grant = e.provider().provide(caster, slot);
			if (grant.isPresent()) return grant;
		}
		return Optional.empty();
	}

	/** Everything the equipment offers, also what another ability keeps off its key. */
	public Set<AbilityId> offers(AbilityCaster caster) {
		Set<AbilityId> out = new LinkedHashSet<>();
		for (Entry e : providers) {
			for (ActionSlot slot : ActionSlot.values()) e.provider().provide(caster, slot).ifPresent(grant -> out.add(grant.ability()));
		}
		return out;
	}

	public Optional<AbilityProvider.Grant> resolve(AbilityCaster caster, ActionSlot slot) {
		Optional<AbilityId> chosen = usable(caster, slot);
		if (chosen.isPresent()) return chosen.map(id -> new AbilityProvider.Grant(id, AbilitySource.INNATE, 1));
		ActionSlot key = slot;
		for (int i = 0; i < ActionSlot.values().length; i++) {
			Optional<AbilityProvider.Grant> own = equipment(caster, key);
			ActionSlot movedTo = own.map(grant -> chosenKey(caster, grant.ability())).orElse(null);
			if (movedTo == null) return own;
			key = movedTo;
		}
		return Optional.empty();
	}

	/** Offered by the equipment, but on no key since the player gave theirs to something else. */
	public Set<AbilityId> withoutKey(AbilityCaster caster) {
		Set<AbilityId> out = new LinkedHashSet<>();
		for (ActionSlot slot : ActionSlot.values()) equipment(caster, slot).ifPresent(grant -> out.add(grant.ability()));
		for (ActionSlot slot : ActionSlot.values()) resolve(caster, slot).ifPresent(grant -> out.remove(grant.ability()));
		return out;
	}

	/** The player's choice, if it can work now. */
	private Optional<AbilityId> usable(AbilityCaster caster, ActionSlot slot) {
		return caster.assigned(slot).filter(id -> registry.get(id)
				.filter(a -> a.checkPrerequisites(new AbilityContext(caster, slot, AbilitySource.INNATE, 1))).isPresent());
	}

	private ActionSlot chosenKey(AbilityCaster caster, AbilityId ability) {
		for (ActionSlot slot : ActionSlot.values()) if (usable(caster, slot).filter(ability::equals).isPresent()) return slot;
		return null;
	}
}
