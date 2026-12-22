package com.mcumod.core.abilities;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Immutable multi-gauge pool. Every mutation returns a new instance: Fabric attachments only sync on
 * {@code setAttached}, so immutability guarantees that every change reaches the clients.
 *
 * <p>{@code values} is keyed by {@link ResourceType#id()} and may contain ids unknown to this build (written by a
 * newer phase); they are preserved untouched.
 */
public record ResourcePool(Map<String, Float> values, Set<String> enabled) {

	public ResourcePool {
		values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
		enabled = Collections.unmodifiableSet(new HashSet<>(enabled));
	}

	/** Fresh pool: every registered type at its initial value, active types enabled. */
	public static ResourcePool createDefault() {
		Map<String, Float> v = new LinkedHashMap<>();
		Set<String> e = new HashSet<>();
		for (ResourceType t : ResourceType.all()) {
			v.put(t.id(), t.initialValue());
			if (t.activeByDefault()) e.add(t.id());
		}
		return new ResourcePool(v, e);
	}

	public float get(ResourceType type) {
		return values.getOrDefault(type.id(), type.initialValue());
	}

	public float ratio(ResourceType type) {
		return get(type) / type.max();
	}

	public boolean isEnabled(ResourceType type) {
		return enabled.contains(type.id());
	}

	public boolean canAfford(ResourceType type, float amount) {
		return isEnabled(type) && get(type) >= amount;
	}

	/** True when a "filling" gauge (heat) has reached its cap. */
	public boolean isSaturated(ResourceType type) {
		return get(type) >= type.max();
	}

	public ResourcePool with(ResourceType type, float value) {
		Map<String, Float> v = new LinkedHashMap<>(values);
		v.put(type.id(), clamp(value, type.max()));
		return new ResourcePool(v, enabled);
	}

	public ResourcePool add(ResourceType type, float delta) {
		return with(type, get(type) + delta);
	}

	public ResourcePool setEnabled(ResourceType type, boolean on) {
		Set<String> e = new HashSet<>(enabled);
		if (on) e.add(type.id()); else e.remove(type.id());
		Map<String, Float> v = new LinkedHashMap<>(values);
		v.putIfAbsent(type.id(), type.initialValue());
		return new ResourcePool(v, e);
	}

	/** One tick of passive regen/decay. */
	public ResourcePool tick() {
		return tick(1);
	}

	/**
	 * Applies {@code steps} ticks of passive regen/decay of every enabled, known type at once (the server ticks
	 * pools every N ticks to limit network sync). Returns {@code this} if nothing changed.
	 */
	public ResourcePool tick(int steps) {
		Map<String, Float> v = null;
		for (ResourceType t : ResourceType.all()) {
			if (!isEnabled(t) || t.regenPerTick() == 0f) continue;
			float cur = get(t);
			float next = clamp(cur + t.regenPerTick() * steps, t.max());
			if (next != cur) {
				if (v == null) v = new LinkedHashMap<>(values);
				v.put(t.id(), next);
			}
		}
		return v == null ? this : new ResourcePool(v, enabled);
	}

	private static float clamp(float value, float max) {
		return Math.max(0f, Math.min(max, value));
	}
}
