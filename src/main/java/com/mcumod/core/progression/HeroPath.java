package com.mcumod.core.progression;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A hero path: its own level, experience, skill points and skill tree. A player may own several.
 *
 * @param id    stable save id (also the lang key {@code hero_path.mcu.<id>})
 * @param color ARGB accent used by the skill screen and the HUD
 */
public record HeroPath(String id, int color) {

	private static final Map<String, HeroPath> ALL = new LinkedHashMap<>();

	public static synchronized HeroPath register(HeroPath path) {
		if (ALL.putIfAbsent(path.id(), path) != null) throw new IllegalStateException("Duplicate hero path " + path.id());
		return path;
	}

	public static HeroPath byId(String id) {
		return ALL.get(id);
	}

	/** Registration order = tab order. */
	public static Collection<HeroPath> all() {
		return Collections.unmodifiableCollection(ALL.values());
	}
}
