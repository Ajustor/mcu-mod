package com.mcumod.core.abilities;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A resource gauge ("réservoir") attached to a player or entity.
 *
 * <p>Types are identified by a stable string id ({@code "arc_energy"}, ...). Saves store values by id, never by
 * ordinal, so later phases can add types without migrating existing worlds (unknown ids survive a load/save).
 *
 * @param id           stable save/network id
 * @param max          default capacity
 * @param regenPerTick passive change per server tick (negative = decay, e.g. heat dissipating)
 * @param startFull    initial value is {@code max} instead of 0
 * @param activeByDefault inactive types are stored but hidden from HUD and refused by the pipeline
 */
public record ResourceType(String id, float max, float regenPerTick, boolean startFull, boolean activeByDefault) {

	private static final Map<String, ResourceType> BY_ID = new LinkedHashMap<>();

	/** Armour / repulsors (Phase 1). What comes back depends on what is worn: {@link com.mcumod.core.progression.ReactorCells}. */
	public static final ResourceType ARC_ENERGY = register(new ResourceType("arc_energy", 1000f, 0f, true, true));
	/** Physical effort: shield guard, throws (Phase 1). */
	public static final ResourceType STAMINA = register(new ResourceType("stamina", 100f, 0.5f, true, true));
	/** Heat build-up, dissipates over time. Full = overheated (Phase 1). */
	public static final ResourceType OVERHEAT = register(new ResourceType("overheat", 100f, -0.4f, false, true));
	/** Magic (Phase 2). Registered now so saves already carry it; inactive until Phase 2 unlocks it. */
	public static final ResourceType MYSTIC_MANA = register(new ResourceType("mystic_mana", 500f, 0.8f, true, false));

	public ResourceType {
		if (id == null || id.isBlank()) throw new IllegalArgumentException("id");
		if (max <= 0) throw new IllegalArgumentException("max must be > 0");
	}

	public static synchronized ResourceType register(ResourceType type) {
		if (BY_ID.putIfAbsent(type.id(), type) != null) {
			throw new IllegalStateException("Duplicate resource type " + type.id());
		}
		return type;
	}

	public static Optional<ResourceType> byId(String id) {
		return Optional.ofNullable(BY_ID.get(id));
	}

	public static Collection<ResourceType> all() {
		return Collections.unmodifiableCollection(BY_ID.values());
	}

	public float initialValue() {
		return startFull ? max : 0f;
	}
}
