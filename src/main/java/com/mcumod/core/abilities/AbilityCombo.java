package com.mcumod.core.abilities;

import java.util.List;

/**
 * Declarative synergy: casting {@code sequence} in order, each step within {@code windowTicks} of the previous one,
 * triggers {@code result}. The result is an ordinary ability (usually free), so it runs through the same pipeline.
 */
public record AbilityCombo(List<AbilityId> sequence, int windowTicks, AbilityId result) {

	public AbilityCombo {
		sequence = List.copyOf(sequence);
		if (sequence.size() < 2) throw new IllegalArgumentException("A combo needs at least two casts");
		if (sequence.contains(result)) throw new IllegalArgumentException("A combo cannot feed itself");
	}
}
