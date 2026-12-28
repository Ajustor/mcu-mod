package com.mcumod.core.abilities;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Immutable cooldown table: ability id → absolute game time (ticks) when it becomes ready again.
 * Using absolute game time (not countdowns) means no per-tick update and no resync is needed while cooling.
 */
public record CooldownTracker(Map<String, Long> readyAt) {

	public static final CooldownTracker EMPTY = new CooldownTracker(Map.of());

	public CooldownTracker {
		readyAt = Collections.unmodifiableMap(new HashMap<>(readyAt));
	}

	public boolean isReady(String abilityId, long now) {
		return now >= readyAt.getOrDefault(abilityId, 0L);
	}

	public long remaining(String abilityId, long now) {
		return Math.max(0L, readyAt.getOrDefault(abilityId, 0L) - now);
	}

	/** Never shortens a rest already running: a channel may have set a longer one than its cost says. */
	public CooldownTracker start(String abilityId, long now, int ticks) {
		if (ticks <= 0) return this;
		Map<String, Long> m = new HashMap<>(readyAt);
		m.merge(abilityId, now + ticks, Math::max);
		return new CooldownTracker(m);
	}

	/** As if it had not been used. */
	public CooldownTracker cancel(String abilityId) {
		if (!readyAt.containsKey(abilityId)) return this;
		Map<String, Long> m = new HashMap<>(readyAt);
		m.remove(abilityId);
		return new CooldownTracker(m);
	}

	/** Drops expired entries (call occasionally, e.g. on save) to keep the table small. */
	public CooldownTracker prune(long now) {
		Map<String, Long> m = new HashMap<>();
		readyAt.forEach((k, v) -> { if (v > now) m.put(k, v); });
		return m.size() == readyAt.size() ? this : new CooldownTracker(m);
	}
}
