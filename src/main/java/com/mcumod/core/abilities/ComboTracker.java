package com.mcumod.core.abilities;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Remembers each caster's last casts and recognises {@link AbilityCombo}s. Longest combo wins. */
public final class ComboTracker {

	private record Cast(AbilityId ability, long time) {
	}

	private static final int MEMORY = 6;
	private final List<AbilityCombo> combos = new ArrayList<>();
	private final Map<Object, Deque<Cast>> history = new HashMap<>();

	public void register(AbilityCombo combo) {
		combos.add(combo);
		combos.sort((a, b) -> b.sequence().size() - a.sequence().size());
	}

	public List<AbilityCombo> combos() {
		return List.copyOf(combos);
	}

	/** Records a cast; returns the ability it completes, if any (the history is then consumed). */
	public Optional<AbilityId> cast(Object caster, AbilityId ability, long now) {
		return cast(caster, ability, now, 0);
	}

	/** @param more ticks added to the window of every combo, for this cast */
	public Optional<AbilityId> cast(Object caster, AbilityId ability, long now, int more) {
		Deque<Cast> casts = history.computeIfAbsent(caster, k -> new ArrayDeque<>());
		casts.addFirst(new Cast(ability, now));
		while (casts.size() > MEMORY) casts.removeLast();
		for (AbilityCombo combo : combos) {
			if (!matches(combo, casts, more)) continue;
			casts.clear();
			return Optional.of(combo.result());
		}
		return Optional.empty();
	}

	private static boolean matches(AbilityCombo combo, Deque<Cast> latestFirst, int more) {
		List<AbilityId> sequence = combo.sequence();
		if (latestFirst.size() < sequence.size()) return false;
		Iterator<Cast> it = latestFirst.iterator();
		long next = -1;
		for (int i = sequence.size() - 1; i >= 0; i--) {
			Cast cast = it.next();
			if (!cast.ability().equals(sequence.get(i))) return false;
			if (next >= 0 && next - cast.time() > combo.windowTicks() + more) return false;
			next = cast.time();
		}
		return true;
	}

	public void forget(Object caster) {
		history.remove(caster);
	}
}
