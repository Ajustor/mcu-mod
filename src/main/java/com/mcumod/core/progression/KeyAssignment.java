package com.mcumod.core.progression;

import com.mcumod.core.abilities.AbilityCaster;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.InputRouter;
import java.util.Optional;

/** Puts an ability on a key, exchanging it with what was there. */
public final class KeyAssignment {

	private KeyAssignment() {
	}

	public static HeroProgress put(InputRouter router, AbilityCaster caster, HeroProgress before, ActionSlot slot, AbilityId ability) {
		ActionSlot from = keyOf(router, caster, before, ability);
		if (from == slot && before.assigned(slot).equals(ability.toString())) return before;
		String replaced = before.assigned(slot);
		HeroProgress after = before.assign(slot, ability.toString());
		if (from != null && from != slot) {
			// Two keys of the equipment exchange by themselves (see InputRouter). Anything else is written down.
			if (replaced.isEmpty() && router.equipment(caster, from).isEmpty()) {
				replaced = router.resolve(caster, slot).map(grant -> grant.ability().toString()).orElse("");
			}
			if (!replaced.isEmpty()) after = after.assign(from, replaced);
			after = settle(router, caster, after, from);
		}
		return settle(router, caster, after, slot);
	}

	/** Back on the key where the equipment puts it anyway: not a choice any more, the key follows the equipment again. */
	private static HeroProgress settle(InputRouter router, AbilityCaster caster, HeroProgress progress, ActionSlot slot) {
		String chosen = progress.assigned(slot);
		Optional<AbilityId> own = router.equipment(caster, slot).map(AbilityProvider.Grant::ability);
		return !chosen.isEmpty() && own.isPresent() && own.get().toString().equals(chosen) ? progress.assign(slot, "") : progress;
	}

	private static ActionSlot keyOf(InputRouter router, AbilityCaster caster, HeroProgress progress, AbilityId ability) {
		for (ActionSlot slot : ActionSlot.values()) if (progress.assigned(slot).equals(ability.toString())) return slot;
		for (ActionSlot slot : ActionSlot.values()) {
			if (router.resolve(caster, slot).filter(grant -> grant.ability().equals(ability)).isPresent()) return slot;
		}
		return null;
	}
}
