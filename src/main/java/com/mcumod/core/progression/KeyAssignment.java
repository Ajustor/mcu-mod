package com.mcumod.core.progression;

import com.mcumod.core.abilities.AbilityCaster;
import com.mcumod.core.abilities.AbilityId;
import com.mcumod.core.abilities.AbilityProvider;
import com.mcumod.core.abilities.ActionSlot;
import com.mcumod.core.abilities.InputRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Puts an ability on a key, exchanging it with what was there. */
public final class KeyAssignment {

	/** Free keys, in the order an ability of an old save tries them: see {@link #moveFromReserve}. */
	private static final List<ActionSlot> FREE = List.of(ActionSlot.SLOT_5, ActionSlot.SLOT_6, ActionSlot.UTILITY, ActionSlot.ULTIMATE, ActionSlot.SECONDARY, ActionSlot.PRIMARY);

	/** @param left what found no key */
	public record Moved(HeroProgress progress, List<AbilityId> left) {
	}

	private KeyAssignment() {
	}

	public static HeroProgress put(InputRouter router, AbilityCaster caster, HeroProgress before, ActionSlot slot, AbilityId ability) {
		if (!slot.isKey()) return before;
		String wanted = router.canonical(ability).toString();
		ActionSlot from = keyOf(router, caster, before, ability);
		if (from == slot && isOn(router, before, slot, ability)) return before;
		String replaced = before.assigned(slot);
		HeroProgress after = before;
		for (ActionSlot other : ActionSlot.values()) if (isOn(router, before, other, ability)) after = after.assign(other, "");
		after = after.assign(slot, wanted);
		if (from != null && from != slot) {
			// Two keys of the equipment exchange by themselves (see InputRouter). Anything else is written down.
			if (replaced.isEmpty() && router.equipment(caster, from).isEmpty()) {
				replaced = router.standing(caster, slot).map(grant -> router.canonical(grant.ability()).toString()).orElse("");
			}
			if (!replaced.isEmpty()) after = after.assign(from, replaced);
			after = settle(router, caster, after, from);
		}
		return settle(router, caster, after, slot);
	}

	/**
	 * For a save from when there were eight keys: what the player had put on the last three goes to a key with nothing on it, and nothing it would
	 * hide, or on none. Nothing is left on those three, so this changes nothing the second time.
	 *
	 * @param used keys that something of theirs uses, though not now
	 */
	public static Moved moveFromReserve(InputRouter router, AbilityCaster caster, HeroProgress before, Predicate<ActionSlot> used) {
		HeroProgress after = before;
		List<AbilityId> left = new ArrayList<>();
		for (ActionSlot place : ActionSlot.reserve()) {
			String id = before.assigned(place);
			if (id.isEmpty()) continue;
			after = after.assign(place, "");
			AbilityId ability = AbilityId.parse(id);
			HeroProgress now = after;
			if (ActionSlot.keys().stream().anyMatch(key -> isOn(router, now, key, ability))) continue;
			Optional<ActionSlot> free = FREE.stream().filter(key -> now.assigned(key).isEmpty() && router.equipment(caster, key).isEmpty()
					&& !router.isClaimed(caster, key) && !used.test(key)).findFirst();
			if (free.isPresent()) after = after.assign(free.get(), router.canonical(ability).toString());
			else left.add(ability);
		}
		return new Moved(after, left);
	}

	/** For a save from when {@code old} was on a key: {@code now} is on that one, or on the one it has already. */
	public static HeroProgress replace(InputRouter router, AbilityCaster caster, HeroProgress before, AbilityId old, AbilityId now) {
		HeroProgress after = before;
		for (ActionSlot slot : ActionSlot.values()) {
			if (!after.assigned(slot).equals(old.toString())) continue;
			after = after.assign(slot, "");
			HeroProgress others = after;
			if (java.util.Arrays.stream(ActionSlot.values()).anyMatch(other -> isOn(router, others, other, now))) continue;
			after = settle(router, caster, after.assign(slot, router.canonical(now).toString()), slot);
		}
		return after;
	}

	/** Back on the key where the equipment puts it anyway: not a choice any more, the key follows the equipment again. */
	private static HeroProgress settle(InputRouter router, AbilityCaster caster, HeroProgress progress, ActionSlot slot) {
		Optional<AbilityId> own = router.equipment(caster, slot).map(AbilityProvider.Grant::ability);
		return own.isPresent() && isOn(router, progress, slot, own.get()) ? progress.assign(slot, "") : progress;
	}

	private static boolean isOn(InputRouter router, HeroProgress progress, ActionSlot slot, AbilityId ability) {
		String id = progress.assigned(slot);
		return !id.isEmpty() && router.canonical(AbilityId.parse(id)).equals(router.canonical(ability));
	}

	private static ActionSlot keyOf(InputRouter router, AbilityCaster caster, HeroProgress progress, AbilityId ability) {
		for (ActionSlot slot : ActionSlot.keys()) if (isOn(router, progress, slot, ability)) return slot;
		for (ActionSlot slot : ActionSlot.keys()) {
			if (router.standing(caster, slot).filter(grant -> router.canonical(grant.ability()).equals(router.canonical(ability))).isPresent()) return slot;
		}
		return null;
	}
}
